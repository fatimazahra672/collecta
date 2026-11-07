package com.collecta.insights_service.service;

import org.springframework.stereotype.Service;
import java.util.HashMap;
import java.util.Map;

@Service
public class StatsService {

    public Map<String, Object> getOverviewStats() {
        Map<String, Object> stats = new HashMap<>();
        stats.put("totalItems", 282);
        stats.put("totalCollections", 6);
        stats.put("averageRating", 4.1);
        stats.put("last30DaysAdded", 24);
        return stats;
    }
}