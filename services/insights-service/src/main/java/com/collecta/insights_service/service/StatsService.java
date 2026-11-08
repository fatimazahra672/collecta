package com.collecta.insights_service.service;

import com.collecta.insights_service.repository.ImportJobRepository;
import org.springframework.stereotype.Service;
import java.util.HashMap;
import java.util.Map;

@Service
public class StatsService {

    private final ImportJobRepository importJobRepository;

    public StatsService(ImportJobRepository importJobRepository) {
        this.importJobRepository = importJobRepository;
    }

    public Map<String, Object> getOverviewStats() {
        Map<String, Object> stats = new HashMap<>();

        // On compte le nombre d'imports dans la base de données
        stats.put("totalItems", importJobRepository.count());

        // Les autres chiffres restent fixes pour l'instant
        stats.put("totalCollections", 6);
        stats.put("averageRating", 4.1);
        stats.put("last30DaysAdded", 24);

        return stats;
    }
}