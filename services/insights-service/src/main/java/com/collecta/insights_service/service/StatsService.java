package com.collecta.insights_service.service;

import com.collecta.insights_service.client.CollectionClient;
import com.collecta.insights_service.client.ItemClient;
import com.collecta.insights_service.repository.ImportJobRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.time.YearMonth;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;

@Service
public class StatsService {

    private static final Logger log = LoggerFactory.getLogger(StatsService.class);
    private static final int MONTHS = 12;

    private final ImportJobRepository importJobRepository;
    private final CollectionClient collectionClient;
    private final ItemClient itemClient;

    public StatsService(ImportJobRepository importJobRepository,
                        CollectionClient collectionClient,
                        ItemClient itemClient) {
        this.importJobRepository = importJobRepository;
        this.collectionClient = collectionClient;
        this.itemClient = itemClient;
    }

    public Map<String, Object> getOverviewStats(String jwtToken) {
        Map<String, Object> stats = new HashMap<>();

        stats.put("totalImports", importJobRepository.count());

        try {
            stats.put("totalCollections", collectionClient.countCollections(jwtToken));
        } catch (Exception e) {
            log.warn("Stats : échec du comptage des collections", e);
            stats.put("totalCollections", 0);
        }

        try {
            stats.put("totalItems", itemClient.countItems(jwtToken));
        } catch (Exception e) {
            log.warn("Stats : échec du comptage des éléments", e);
            stats.put("totalItems", 0);
        }

        try {
            // Arrondi à une décimale : 4.4358… devient 4.4
            double average = itemClient.getAverageRating(jwtToken);
            stats.put("averageRating", Math.round(average * 10) / 10.0);
        } catch (Exception e) {
            log.warn("Stats : échec du calcul de la note moyenne", e);
            stats.put("averageRating", 0.0);
        }

        try {
            stats.put("last30DaysAdded", itemClient.getLast30DaysCount(jwtToken));
        } catch (Exception e) {
            log.warn("Stats : échec du comptage des ajouts sur 30 jours", e);
            stats.put("last30DaysAdded", 0);
        }

        return stats;
    }

    public Map<String, Object> getDetailedStats(String jwtToken) {
        Map<String, Object> details = new HashMap<>();
        // "byType" : à calculer à partir du type des collections (voir CollectionClient)

        Map<Integer, Long> byRating = Map.of();
        try {
            Map<Integer, Long> result = itemClient.getCountByRating(jwtToken);
            if (result != null) byRating = result;
        } catch (Exception e) {
            log.warn("Stats : échec de la répartition par note", e);
        }
        details.put("byRating", fillRatings(byRating));

        Map<String, Long> byMonth = Map.of();
        try {
            Map<String, Long> result = itemClient.getCountByMonth(jwtToken);
            if (result != null) byMonth = result;
        } catch (Exception e) {
            log.warn("Stats : échec de la répartition par mois", e);
        }
        details.put("byMonth", fillLast12Months(byMonth));

        return details;
    }

    /** Notes de 1 à 5 dans l'ordre, avec 0 pour les notes absentes. */
    private static Map<Integer, Long> fillRatings(Map<Integer, Long> counts) {
        Map<Integer, Long> result = new LinkedHashMap<>();
        for (int rating = 1; rating <= 5; rating++) {
            result.put(rating, 0L);
        }
        counts.forEach((rating, count) -> {
            if (rating != null && rating >= 1 && rating <= 5 && count != null) {
                result.put(rating, count);
            }
        });
        return result;
    }

    /** Les 12 derniers mois dans l'ordre ("2025-12" … "2026-11"), avec 0 pour les mois vides. */
    private static Map<String, Long> fillLast12Months(Map<String, Long> counts) {
        Map<String, Long> normalized = new HashMap<>();
        counts.forEach((key, count) -> {
            if (key != null && key.length() >= 7 && count != null) {
                // Accepte "2026-11" comme "2026-11-01 00:00:00"
                normalized.merge(key.substring(0, 7), count, Long::sum);
            }
        });

        Map<String, Long> result = new LinkedHashMap<>();
        YearMonth current = YearMonth.now();
        for (int i = MONTHS - 1; i >= 0; i--) {
            String month = current.minusMonths(i).toString();
            result.put(month, normalized.getOrDefault(month, 0L));
        }
        return result;
    }
}