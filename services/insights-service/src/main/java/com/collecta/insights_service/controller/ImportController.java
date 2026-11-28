package com.collecta.insights_service.controller;

import com.collecta.insights_service.entity.ImportJob;
import com.collecta.insights_service.repository.ImportJobRepository;
import com.collecta.insights_service.service.CsvParser;
import com.collecta.insights_service.service.ImportService;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Base64;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

@RestController
@RequestMapping("/api/v1/imports")
public class ImportController {

    // Extrait la valeur du claim "sub" dans le JSON du JWT (sans dépendre de Jackson)
    private static final Pattern SUB_PATTERN = Pattern.compile("\"sub\"\\s*:\\s*\"([^\"]+)\"");

    private final ImportJobRepository importJobRepository;
    private final ImportService importService;

    public ImportController(ImportJobRepository importJobRepository, ImportService importService) {
        this.importJobRepository = importJobRepository;
        this.importService = importService;
    }

    @PostMapping(consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<?> startImport(@RequestHeader("Authorization") String authorization,
                                         @RequestParam("file") MultipartFile file,
                                         @RequestParam("collectionId") UUID collectionId) {
        String token = stripBearer(authorization);
        UUID userId = extractUserId(token);
        if (userId == null) {
            return ResponseEntity.status(401).body(Map.of("message", "Jeton invalide."));
        }
        if (file == null || file.isEmpty()) {
            return ResponseEntity.badRequest().body(Map.of("message", "Le fichier est vide."));
        }

        // --- LECTURE DU FICHIER (pendant la requête : le fichier temporaire
        //     est supprimé dès que la requête se termine) ---
        List<List<String>> rows;
        try {
            String content = new String(file.getBytes(), StandardCharsets.UTF_8);
            rows = CsvParser.parse(content);
        } catch (Exception e) {
            return ResponseEntity.badRequest()
                    .body(Map.of("message", "Impossible de lire le fichier : " + e.getMessage()));
        }

        if (rows.size() < 2) {
            return ResponseEntity.badRequest()
                    .body(Map.of("message", "Le fichier ne contient aucune ligne de données."));
        }

        List<String> header = rows.get(0);
        List<List<String>> data = new ArrayList<>(rows.subList(1, rows.size()));

        String source = CsvParser.detectSource(header);
        if (source == null) {
            return ResponseEntity.badRequest().body(Map.of("message",
                    "Format non reconnu : utilisez un export CSV Goodreads ou Letterboxd."));
        }

        ImportJob job = new ImportJob();
        job.setUserId(userId);
        job.setStatus("PROCESSING");
        job.setSource(source);
        job.setTotalRows(data.size());
        job.setProcessedRows(0);
        job.setCreatedAt(LocalDateTime.now());

        ImportJob savedJob = importJobRepository.save(job);

        // Traitement en arrière-plan : création des éléments dans item-service
        importService.processImportAsync(savedJob.getId(), token, collectionId, header, data);

        return ResponseEntity.ok(savedJob);
    }

    @GetMapping("/{jobId}")
    public ResponseEntity<ImportJob> getImportStatus(@RequestHeader("Authorization") String authorization,
                                                     @PathVariable UUID jobId) {
        UUID userId = extractUserId(stripBearer(authorization));
        return importJobRepository.findById(jobId)
                .filter(job -> userId != null && userId.equals(job.getUserId()))
                .map(ResponseEntity::ok)
                .orElse(ResponseEntity.notFound().build());
    }

    private static String stripBearer(String authorization) {
        if (authorization == null) {
            return "";
        }
        return authorization.startsWith("Bearer ") ? authorization.substring(7) : authorization;
    }

    /**
     * Lit l'identifiant utilisateur (claim "sub") dans le JWT.
     * La signature est déjà vérifiée par la gateway.
     */
    private static UUID extractUserId(String token) {
        try {
            String[] parts = token.split("\\.");
            String payload = new String(Base64.getUrlDecoder().decode(parts[1]), StandardCharsets.UTF_8);
            Matcher matcher = SUB_PATTERN.matcher(payload);
            return matcher.find() ? UUID.fromString(matcher.group(1)) : null;
        } catch (Exception e) {
            return null;
        }
    }
}