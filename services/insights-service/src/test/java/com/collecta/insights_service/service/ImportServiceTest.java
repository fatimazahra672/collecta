package com.collecta.insights_service.service;

import com.collecta.insights_service.client.ItemClient;
import com.collecta.insights_service.entity.ImportJob;
import com.collecta.insights_service.repository.ImportJobRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.web.client.HttpClientErrorException;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyMap;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/**
 * Tests unitaires d'ImportService : ItemClient et le repository sont simules (Mockito).
 * @Async n'a pas d'effet ici : processImportAsync s'execute de facon synchrone.
 */
@ExtendWith(MockitoExtension.class)
class ImportServiceTest {

    private static final String TOKEN = "jwt-token";
    private static final List<String> GOODREADS_HEADER = List.of(
            "Book Id", "Title", "Author", "My Rating", "Exclusive Shelf", "Bookshelves", "My Review",
            "ISBN", "ISBN13", "Number of Pages", "Publisher", "Original Publication Year");
    private static final List<String> LETTERBOXD_HEADER = List.of("Date", "Name", "Year", "Letterboxd URI", "Rating");

    @Mock
    private ImportJobRepository importJobRepository;
    @Mock
    private ItemClient itemClient;

    private ImportService importService;
    private ImportJob job;
    private UUID jobId;
    private UUID collectionId;

    @BeforeEach
    void setUp() {
        importService = new ImportService(importJobRepository, itemClient);
        jobId = UUID.randomUUID();
        collectionId = UUID.randomUUID();
        job = new ImportJob();
        job.setSource(CsvParser.SOURCE_GOODREADS);

        lenient().when(importJobRepository.findById(jobId)).thenReturn(Optional.of(job));
        lenient().when(importJobRepository.save(any(ImportJob.class))).thenAnswer(inv -> inv.getArgument(0));
        lenient().when(itemClient.listCollectionItems(collectionId, TOKEN)).thenReturn(List.of());
    }

    // ---------- outils ----------

    private static List<String> goodreadsRow(String title, String author, String rating, String shelf, String bookshelves) {
        return List.of("1001", title, author, rating, shelf, bookshelves, "",
                "=\"0441569595\"", "", "412", "Ace", "1965");
    }

    @SuppressWarnings("unchecked")
    private List<Map<String, Object>> createdItems(int expected) {
        ArgumentCaptor<Map<String, Object>> captor = ArgumentCaptor.forClass(Map.class);
        verify(itemClient, times(expected)).createItem(eq(collectionId), captor.capture(), eq(TOKEN));
        return captor.getAllValues();
    }

    private static Map<String, Object> byTitle(List<Map<String, Object>> items, String title) {
        return items.stream().filter(i -> title.equals(i.get("title"))).findFirst().orElseThrow();
    }

    // ---------- Goodreads ----------

    @Test
    @SuppressWarnings("unchecked")
    void goodreads_convertit_tous_les_champs() {
        List<List<String>> rows = List.of(goodreadsRow("Dune", "Frank Herbert", "5", "read", "sci-fi, read, Classics"));

        importService.processImportAsync(jobId, TOKEN, collectionId, GOODREADS_HEADER, rows);

        Map<String, Object> item = createdItems(1).get(0);
        assertThat(item).containsEntry("title", "Dune")
                .containsEntry("creator", "Frank Herbert")
                .containsEntry("rating", 5)
                .containsEntry("status", "FINISHED")
                .doesNotContainKey("notes");                    // critique vide => absente
        assertThat((List<String>) item.get("tags")).containsExactly("sci-fi", "classics"); // "read" n'est pas un tag

        Map<String, Object> metadata = (Map<String, Object>) item.get("metadata");
        assertThat(metadata).containsEntry("source", "goodreads")
                .containsEntry("goodreadsId", "1001")
                .containsEntry("isbn", "0441569595")             // ="..." nettoye
                .containsEntry("pages", 412)
                .containsEntry("publisher", "Ace")
                .containsEntry("year", 1965)
                .doesNotContainKey("isbn13");
    }

    @Test
    void goodreads_etageres_converties_en_statuts_et_note_zero_ignoree() {
        List<List<String>> rows = List.of(
                goodreadsRow("A lire", "X", "0", "to-read", ""),
                goodreadsRow("En cours", "Y", "4", "currently-reading", ""),
                goodreadsRow("Sans etagere", "Z", "", "", ""));

        importService.processImportAsync(jobId, TOKEN, collectionId, GOODREADS_HEADER, rows);

        List<Map<String, Object>> items = createdItems(3);
        assertThat(byTitle(items, "A lire")).containsEntry("status", "WISHLIST").doesNotContainKey("rating");
        assertThat(byTitle(items, "En cours")).containsEntry("status", "IN_PROGRESS").containsEntry("rating", 4);
        assertThat(byTitle(items, "Sans etagere")).containsEntry("status", "OWNED");
    }

    // ---------- Letterboxd ----------

    @Test
    @SuppressWarnings("unchecked")
    void letterboxd_convertit_et_arrondit_la_note() {
        job.setSource(CsvParser.SOURCE_LETTERBOXD);
        List<List<String>> rows = List.of(
                List.of("2026-01-10", "Blade Runner", "1982", "https://boxd.it/abc", "3.5"));

        importService.processImportAsync(jobId, TOKEN, collectionId, LETTERBOXD_HEADER, rows);

        Map<String, Object> item = createdItems(1).get(0);
        assertThat(item).containsEntry("title", "Blade Runner")
                .containsEntry("rating", 4)                      // 3.5 arrondi
                .containsEntry("status", "FINISHED");
        assertThat((Map<String, Object>) item.get("metadata"))
                .containsEntry("source", "letterboxd")
                .containsEntry("year", 1982)
                .containsEntry("letterboxdUri", "https://boxd.it/abc")
                .containsEntry("watchedDate", "2026-01-10");
    }

    // ---------- doublons (import idempotent) ----------

    @Test
    void ignore_les_doublons_existants_et_internes_au_fichier() {
        when(itemClient.listCollectionItems(collectionId, TOKEN))
                .thenReturn(List.of(Map.of("title", "DUNE ", "creator", "frank herbert")));
        List<List<String>> rows = List.of(
                goodreadsRow("Dune", "Frank Herbert", "5", "read", ""),         // deja dans la collection
                goodreadsRow("Neuromancer", "William Gibson", "4", "read", ""),
                goodreadsRow("Neuromancer", "William Gibson", "4", "read", "")); // doublon dans le fichier

        importService.processImportAsync(jobId, TOKEN, collectionId, GOODREADS_HEADER, rows);

        assertThat(byTitle(createdItems(1), "Neuromancer")).isNotNull();
        assertThat(job.getStatus()).isEqualTo("COMPLETED");
        assertThat(job.getProcessedRows()).isEqualTo(3);
        assertThat(job.getErrorMessage())
                .isEqualTo("1 élément(s) créé(s) · 2 doublon(s) ignoré(s) · 0 erreur(s)");
        assertThat(job.getFinishedAt()).isNotNull();
    }

    @Test
    void continue_si_la_lecture_des_elements_existants_echoue() {
        when(itemClient.listCollectionItems(collectionId, TOKEN)).thenThrow(new RuntimeException("item-service KO"));

        importService.processImportAsync(jobId, TOKEN, collectionId, GOODREADS_HEADER,
                List.of(goodreadsRow("Dune", "Frank Herbert", "5", "read", "")));

        createdItems(1);
        assertThat(job.getStatus()).isEqualTo("COMPLETED");
    }

    // ---------- erreurs ----------

    @Test
    void ligne_sans_titre_comptee_en_erreur_et_job_failed() {
        importService.processImportAsync(jobId, TOKEN, collectionId, GOODREADS_HEADER,
                List.of(goodreadsRow("", "Inconnu", "3", "read", "")));

        verify(itemClient, never()).createItem(any(), anyMap(), any());
        assertThat(job.getStatus()).isEqualTo("FAILED");               // 0 cree et au moins 1 erreur
        assertThat(job.getErrorMessage()).contains("1 erreur(s)").contains("ligne 2 : titre manquant");
    }

    @Test
    void erreur_http_sur_une_ligne_n_arrete_pas_l_import() {
        HttpClientErrorException badRequest = new HttpClientErrorException(HttpStatus.BAD_REQUEST, "Bad Request",
                "{\"error\":\"status invalide\"}".getBytes(StandardCharsets.UTF_8), StandardCharsets.UTF_8);
        doThrow(badRequest).when(itemClient)
                .createItem(eq(collectionId), any(), eq(TOKEN));
        List<List<String>> rows = List.of(goodreadsRow("Dune", "Frank Herbert", "5", "read", ""));

        importService.processImportAsync(jobId, TOKEN, collectionId, GOODREADS_HEADER, rows);

        assertThat(job.getStatus()).isEqualTo("FAILED");
        assertThat(job.getErrorMessage()).contains("0 élément(s) créé(s)").contains("ligne 2 : 400");
    }

    @Test
    void erreur_inattendue_sur_une_ligne_comptee_puis_import_continue() {
        AtomicInteger calls = new AtomicInteger();
        doAnswer(inv -> {
            if (calls.getAndIncrement() == 0) {
                throw new IllegalStateException("panne reseau");   // 1er appel en echec, les suivants OK
            }
            return null;
        }).when(itemClient).createItem(eq(collectionId), any(), eq(TOKEN));
        List<List<String>> rows = List.of(
                goodreadsRow("Dune", "Frank Herbert", "5", "read", ""),
                goodreadsRow("Neuromancer", "William Gibson", "4", "read", ""));

        importService.processImportAsync(jobId, TOKEN, collectionId, GOODREADS_HEADER, rows);

        verify(itemClient, times(2)).createItem(eq(collectionId), any(), eq(TOKEN));
        assertThat(job.getStatus()).isEqualTo("COMPLETED");            // au moins 1 element cree
        assertThat(job.getErrorMessage())
                .startsWith("1 élément(s) créé(s) · 0 doublon(s) ignoré(s) · 1 erreur(s)")
                .contains("panne reseau");
    }

    @Test
    void erreur_globale_marque_le_job_failed() {
        // un en-tete null fait echouer l'import avant la premiere ligne
        importService.processImportAsync(jobId, TOKEN, collectionId, null,
                List.of(goodreadsRow("Dune", "Frank Herbert", "5", "read", "")));

        assertThat(job.getStatus()).isEqualTo("FAILED");
        assertThat(job.getErrorMessage()).startsWith("Import interrompu");
        assertThat(job.getFinishedAt()).isNotNull();
    }

    // ---------- divers ----------

    @Test
    void job_introuvable_ne_fait_rien() {
        UUID unknown = UUID.randomUUID();
        when(importJobRepository.findById(unknown)).thenReturn(Optional.empty());

        importService.processImportAsync(unknown, TOKEN, collectionId, GOODREADS_HEADER, List.of());

        verifyNoInteractions(itemClient);
        verify(importJobRepository, never()).save(any());
    }

    @Test
    void progression_enregistree_toutes_les_10_lignes() {
        List<List<String>> rows = new ArrayList<>();
        for (int i = 0; i < 12; i++) {
            rows.add(goodreadsRow("Livre " + i, "Auteur " + i, "3", "read", ""));
        }

        importService.processImportAsync(jobId, TOKEN, collectionId, GOODREADS_HEADER, rows);

        createdItems(12);
        verify(importJobRepository, times(2)).save(job);               // a la 10e ligne + a la fin
        assertThat(job.getProcessedRows()).isEqualTo(12);
    }
}