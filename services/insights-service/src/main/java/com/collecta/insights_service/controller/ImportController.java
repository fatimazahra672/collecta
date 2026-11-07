package com.collecta.insights_service.controller;

import com.collecta.insights_service.entity.ImportJob;
import com.collecta.insights_service.repository.ImportJobRepository;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.time.LocalDateTime;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/imports")
public class ImportController {

    private final ImportJobRepository importJobRepository;

    public ImportController(ImportJobRepository importJobRepository) {
        this.importJobRepository = importJobRepository;
    }

    @PostMapping
    public ResponseEntity<ImportJob> startImport(@RequestParam("file") MultipartFile file) {
        ImportJob job = new ImportJob();
        job.setUserId(UUID.randomUUID()); 
        job.setStatus("PROCESSING");
        job.setSource("CSV");
        job.setTotalRows(0);
        job.setProcessedRows(0);
        job.setCreatedAt(LocalDateTime.now());

        ImportJob savedJob = importJobRepository.save(job);
        return ResponseEntity.ok(savedJob);
    }

    @GetMapping("/{jobId}")
    public ResponseEntity<ImportJob> getImportStatus(@PathVariable UUID jobId) {
        return importJobRepository.findById(jobId)
                .map(ResponseEntity::ok)
                .orElse(ResponseEntity.notFound().build());
    }
}