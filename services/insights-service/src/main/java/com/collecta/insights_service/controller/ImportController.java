package com.collecta.insights_service.controller;

import com.collecta.insights_service.entity.ImportJob;
import com.collecta.insights_service.repository.ImportJobRepository;
import com.collecta.insights_service.service.ImportService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.time.LocalDateTime;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/imports")
public class ImportController {

    private final ImportJobRepository importJobRepository;
    private final ImportService importService;

    public ImportController(ImportJobRepository importJobRepository, ImportService importService) {
        this.importJobRepository = importJobRepository;
        this.importService = importService;
    }

    @PostMapping
    public ResponseEntity<ImportJob> startImport(@RequestParam("file") MultipartFile file) {
        ImportJob job = new ImportJob();
        job.setUserId(UUID.randomUUID()); // Faux ID pour l'instant
        job.setStatus("PROCESSING");
        job.setSource("CSV");
        job.setProcessedRows(0);
        job.setCreatedAt(LocalDateTime.now());

        int totalLines = 0;

        // --- LECTURE DU FICHIER CSV ---
        try (BufferedReader reader = new BufferedReader(new InputStreamReader(file.getInputStream()))) {
            // On compte les lignes en ignorant la première (souvent l'en-tête)
            long count = reader.lines().skip(1).count();
            totalLines = (int) count;
        } catch (Exception e) {
            job.setStatus("FAILED");
            job.setErrorMessage("Erreur lors de la lecture du fichier : " + e.getMessage());
        }

        job.setTotalRows(totalLines);

        // On sauvegarde la tâche initiale
        ImportJob savedJob = importJobRepository.save(job);

        // On lance le traitement en arrière-plan (asynchrone)
        importService.processImportAsync(savedJob);

        return ResponseEntity.ok(savedJob);
    }

    @GetMapping("/{jobId}")
    public ResponseEntity<ImportJob> getImportStatus(@PathVariable UUID jobId) {
        return importJobRepository.findById(jobId)
                .map(ResponseEntity::ok)
                .orElse(ResponseEntity.notFound().build());
    }
}