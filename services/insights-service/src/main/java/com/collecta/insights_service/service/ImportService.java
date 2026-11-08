package com.collecta.insights_service.service;

import com.collecta.insights_service.entity.ImportJob;
import com.collecta.insights_service.repository.ImportJobRepository;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;

@Service
public class ImportService {

    private final ImportJobRepository importJobRepository;

    public ImportService(ImportJobRepository importJobRepository) {
        this.importJobRepository = importJobRepository;
    }

    // @Async permettra de lancer ce traitement en arrière-plan (il faudra activer @EnableAsync)
    @Async
    public void processImportAsync(ImportJob job) {
        try {
            // On simule un temps de traitement (ex: 5 secondes)
            Thread.sleep(5000);

            // On met à jour la progression (fictive pour l'instant)
            job.setProcessedRows(job.getTotalRows());
            job.setStatus("COMPLETED");
            job.setFinishedAt(LocalDateTime.now());

            // On sauvegarde la mise à jour en base
            importJobRepository.save(job);

        } catch (InterruptedException e) {
            job.setStatus("FAILED");
            job.setErrorMessage("Traitement interrompu");
            importJobRepository.save(job);
        }
    }
}