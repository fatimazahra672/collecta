package com.collecta.insights_service.service;

import com.collecta.insights_service.client.ItemClient;
import com.collecta.insights_service.entity.ImportJob;
import com.collecta.insights_service.repository.ImportJobRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;
import org.springframework.web.client.HttpStatusCodeException;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

@Service
public class ImportService {

    private static final Logger log = LoggerFactory.getLogger(ImportService.class);

    // ⚠️ À ADAPTER aux valeurs de statut acceptées par ItemRequest (item-service)
    private static final String STATUS_FINISHED = "FINISHED";       // Terminé
    private static final String STATUS_WISHLIST = "WISHLIST";       // Wishlist
    private static final String STATUS_IN_PROGRESS = "IN_PROGRESS"; // En cours
    private static final String STATUS_OWNED = "OWNED";             // Possédé

    // Étagères Goodreads qui sont des statuts, pas des tags
    private static final Set<String> GOODREADS_STATUS_SHELVES = Set.of("read", "to-read", "currently-reading");

    private static final int SAVE_PROGRESS_EVERY = 10;
    private static final int MESSAGE_MAX_LENGTH = 250;

    private final ImportJobRepository importJobRepository;
    private final ItemClient itemClient;

    public ImportService(ImportJobRepository importJobRepository, ItemClient itemClient) {
        this.importJobRepository = importJobRepository;
        this.itemClient = itemClient;
    }

    @Async
    public void processImportAsync(UUID jobId, String jwtToken, UUID collectionId,
                                   List<String> header, List<List<String>> rows) {
        ImportJob job = importJobRepository.findById(jobId).orElse(null);
        if (job == null) {
            log.warn("Import {} introuvable", jobId);
            return;
        }

        int processed = 0;
        int created = 0;
        int duplicates = 0;
        int errors = 0;
        String firstError = null;

        try {
            Map<String, Integer> index = CsvParser.headerIndex(header);
            boolean letterboxd = CsvParser.SOURCE_LETTERBOXD.equals(job.getSource());

            // Éléments déjà présents dans la collection : une relance du même
            // fichier ne recrée rien (import idempotent)
            Set<String> knownKeys = loadExistingKeys(collectionId, jwtToken);

            for (List<String> row : rows) {
                int lineNumber = processed + 2; // +1 pour l'en-tête, +1 car les lignes commencent à 1
                try {
                    Map<String, Object> item = letterboxd ? fromLetterboxd(row, index) : fromGoodreads(row, index);
                    if (item == null) {
                        errors++;
                        if (firstError == null) firstError = "ligne " + lineNumber + " : titre manquant";
                    } else if (!knownKeys.add(itemKey(item.get("title"), item.get("creator")))) {
                        duplicates++;
                    } else {
                        itemClient.createItem(collectionId, item, jwtToken);
                        created++;
                    }
                } catch (HttpStatusCodeException e) {
                    errors++;
                    log.warn("Import {} ligne {} refusée : {} {}", jobId, lineNumber,
                            e.getStatusCode(), e.getResponseBodyAsString());
                    if (firstError == null) {
                        firstError = "ligne " + lineNumber + " : " + e.getStatusCode().value() + " "
                                + truncate(e.getResponseBodyAsString(), 120);
                    }
                } catch (Exception e) {
                    errors++;
                    log.warn("Import {} ligne {} en erreur", jobId, lineNumber, e);
                    if (firstError == null) firstError = "ligne " + lineNumber + " : " + truncate(e.getMessage(), 120);
                }

                processed++;
                if (processed % SAVE_PROGRESS_EVERY == 0) {
                    job.setProcessedRows(processed);
                    job = importJobRepository.save(job);
                }
            }

            job.setProcessedRows(processed);
            job.setStatus(created == 0 && errors > 0 ? "FAILED" : "COMPLETED");
            job.setErrorMessage(summary(created, duplicates, errors, firstError));
            job.setFinishedAt(LocalDateTime.now());
            importJobRepository.save(job);
            log.info("Import {} terminé : {} créés, {} doublons, {} erreurs", jobId, created, duplicates, errors);

        } catch (Exception e) {
            log.error("Import {} interrompu", jobId, e);
            job.setProcessedRows(processed);
            job.setStatus("FAILED");
            job.setErrorMessage(truncate("Import interrompu : " + e.getMessage(), MESSAGE_MAX_LENGTH));
            job.setFinishedAt(LocalDateTime.now());
            importJobRepository.save(job);
        }
    }

    // --- CONVERSION DES LIGNES ---

    private Map<String, Object> fromGoodreads(List<String> row, Map<String, Integer> index) {
        String title = CsvParser.value(row, index, "title");
        if (title == null) {
            return null;
        }

        Map<String, Object> item = new HashMap<>();
        item.put("title", title);
        putIfNotNull(item, "creator", CsvParser.value(row, index, "author"));
        putIfNotNull(item, "rating", parseRating(CsvParser.value(row, index, "my rating")));
        putIfNotNull(item, "notes", CsvParser.value(row, index, "my review"));

        String shelf = CsvParser.value(row, index, "exclusive shelf");
        item.put("status", goodreadsStatus(shelf));

        List<String> tags = new ArrayList<>();
        String shelves = CsvParser.value(row, index, "bookshelves");
        if (shelves != null) {
            for (String s : shelves.split(",")) {
                String tag = s.trim().toLowerCase();
                if (!tag.isEmpty() && !GOODREADS_STATUS_SHELVES.contains(tag) && !tags.contains(tag)) {
                    tags.add(tag);
                }
            }
        }
        item.put("tags", tags);

        Map<String, Object> metadata = new HashMap<>();
        metadata.put("source", "goodreads");
        putIfNotNull(metadata, "goodreadsId", CsvParser.value(row, index, "book id"));
        putIfNotNull(metadata, "isbn", cleanIsbn(CsvParser.value(row, index, "isbn")));
        putIfNotNull(metadata, "isbn13", cleanIsbn(CsvParser.value(row, index, "isbn13")));
        putIfNotNull(metadata, "pages", parseInteger(CsvParser.value(row, index, "number of pages")));
        putIfNotNull(metadata, "publisher", CsvParser.value(row, index, "publisher"));
        String year = CsvParser.value(row, index, "original publication year");
        if (year == null) year = CsvParser.value(row, index, "year published");
        putIfNotNull(metadata, "year", parseInteger(year));
        item.put("metadata", metadata);

        return item;
    }

    private Map<String, Object> fromLetterboxd(List<String> row, Map<String, Integer> index) {
        String title = CsvParser.value(row, index, "name");
        if (title == null) {
            return null;
        }

        Map<String, Object> item = new HashMap<>();
        item.put("title", title);
        putIfNotNull(item, "rating", parseRating(CsvParser.value(row, index, "rating")));
        item.put("status", STATUS_FINISHED); // un film exporté par Letterboxd a été vu
        item.put("tags", new ArrayList<String>());

        Map<String, Object> metadata = new HashMap<>();
        metadata.put("source", "letterboxd");
        putIfNotNull(metadata, "year", parseInteger(CsvParser.value(row, index, "year")));
        putIfNotNull(metadata, "letterboxdUri", CsvParser.value(row, index, "letterboxd uri"));
        putIfNotNull(metadata, "watchedDate", CsvParser.value(row, index, "date"));
        item.put("metadata", metadata);

        return item;
    }

    private String goodreadsStatus(String shelf) {
        if (shelf == null) {
            return STATUS_OWNED;
        }
        return switch (shelf.toLowerCase()) {
            case "read" -> STATUS_FINISHED;
            case "to-read" -> STATUS_WISHLIST;
            case "currently-reading" -> STATUS_IN_PROGRESS;
            default -> STATUS_OWNED;
        };
    }

    // --- DOUBLONS ---

    private Set<String> loadExistingKeys(UUID collectionId, String jwtToken) {
        Set<String> keys = new HashSet<>();
        try {
            for (Map<String, Object> existing : itemClient.listCollectionItems(collectionId, jwtToken)) {
                keys.add(itemKey(existing.get("title"), existing.get("creator")));
            }
        } catch (Exception e) {
            // On continue : seuls les doublons internes au fichier seront détectés
            log.warn("Impossible de lire les éléments existants de la collection {}", collectionId, e);
        }
        return keys;
    }

    private static String itemKey(Object title, Object creator) {
        String t = title == null ? "" : title.toString().trim().toLowerCase();
        String c = creator == null ? "" : creator.toString().trim().toLowerCase();
        return t + "|" + c;
    }

    // --- UTILITAIRES ---

    /** Note entre 1 et 5 ; 0 ou vide = non noté (null). Arrondit les demi-étoiles Letterboxd. */
    private static Integer parseRating(String value) {
        if (value == null) {
            return null;
        }
        try {
            long rating = Math.round(Double.parseDouble(value.replace(',', '.')));
            if (rating < 1) return null;
            return (int) Math.min(rating, 5);
        } catch (NumberFormatException e) {
            return null;
        }
    }

    private static Integer parseInteger(String value) {
        if (value == null) {
            return null;
        }
        try {
            return Integer.parseInt(value.trim());
        } catch (NumberFormatException e) {
            return null;
        }
    }

    /** Goodreads exporte parfois les ISBN sous la forme ="0441569595". */
    private static String cleanIsbn(String value) {
        if (value == null) {
            return null;
        }
        String cleaned = value.replace("=", "").replace("\"", "").trim();
        return cleaned.isEmpty() ? null : cleaned;
    }

    private static void putIfNotNull(Map<String, Object> map, String key, Object value) {
        if (value != null) {
            map.put(key, value);
        }
    }

    private static String summary(int created, int duplicates, int errors, String firstError) {
        String text = created + " élément(s) créé(s) · " + duplicates + " doublon(s) ignoré(s) · "
                + errors + " erreur(s)";
        if (firstError != null) {
            text += " — " + firstError;
        }
        return truncate(text, MESSAGE_MAX_LENGTH);
    }

    private static String truncate(String text, int max) {
        if (text == null) {
            return "";
        }
        return text.length() <= max ? text : text.substring(0, max - 1) + "…";
    }
}