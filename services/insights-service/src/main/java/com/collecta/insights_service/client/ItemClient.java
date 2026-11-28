package com.collecta.insights_service.client;

import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.*;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestTemplate;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@Component
public class ItemClient {

    private static final String BASE_URL = "http://item-service:8083/api/v1";

    private final RestTemplate restTemplate;

    public ItemClient(RestTemplate restTemplate) {
        this.restTemplate = restTemplate;
    }

    public long countItems(String jwtToken) {
        String url = BASE_URL + "/items/count";
        HttpEntity<String> entity = new HttpEntity<>(authHeaders(jwtToken));
        ResponseEntity<Long> response = restTemplate.exchange(url, HttpMethod.GET, entity, Long.class);
        return response.getBody() != null ? response.getBody() : 0L;
    }

    public double getAverageRating(String jwtToken) {
        String url = BASE_URL + "/items/stats/average-rating";
        HttpEntity<String> entity = new HttpEntity<>(authHeaders(jwtToken));
        ResponseEntity<Double> response = restTemplate.exchange(url, HttpMethod.GET, entity, Double.class);
        return response.getBody() != null ? response.getBody() : 0.0;
    }

    public long getLast30DaysCount(String jwtToken) {
        String url = BASE_URL + "/items/stats/last-30-days";
        HttpEntity<String> entity = new HttpEntity<>(authHeaders(jwtToken));
        ResponseEntity<Long> response = restTemplate.exchange(url, HttpMethod.GET, entity, Long.class);
        return response.getBody() != null ? response.getBody() : 0L;
    }

    // --- MÉTHODES POUR LES GRAPHIQUES ---

    public Map<Integer, Long> getCountByRating(String jwtToken) {
        String url = BASE_URL + "/items/stats/by-rating";
        HttpEntity<String> entity = new HttpEntity<>(authHeaders(jwtToken));
        return restTemplate.exchange(url, HttpMethod.GET, entity,
                new ParameterizedTypeReference<Map<Integer, Long>>() {}).getBody();
    }

    public Map<String, Long> getCountByMonth(String jwtToken) {
        String url = BASE_URL + "/items/stats/by-month";
        HttpEntity<String> entity = new HttpEntity<>(authHeaders(jwtToken));
        return restTemplate.exchange(url, HttpMethod.GET, entity,
                new ParameterizedTypeReference<Map<String, Long>>() {}).getBody();
    }

    // --- MÉTHODES POUR L'IMPORT CSV ---

    /** Crée un élément dans une collection (POST /collections/{id}/items). */
    public void createItem(UUID collectionId, Map<String, Object> item, String jwtToken) {
        String url = BASE_URL + "/collections/" + collectionId + "/items";
        HttpHeaders headers = authHeaders(jwtToken);
        headers.setContentType(MediaType.APPLICATION_JSON);
        restTemplate.exchange(url, HttpMethod.POST, new HttpEntity<>(item, headers), Void.class);
    }

    /** Lit tous les éléments d'une collection, page par page (100 par page). */
    @SuppressWarnings("unchecked")
    public List<Map<String, Object>> listCollectionItems(UUID collectionId, String jwtToken) {
        List<Map<String, Object>> all = new ArrayList<>();
        HttpEntity<String> entity = new HttpEntity<>(authHeaders(jwtToken));
        int page = 0;
        int totalPages = 1;

        while (page < totalPages && page < 100) {
            String url = BASE_URL + "/collections/" + collectionId + "/items?page=" + page + "&size=100";
            Map<String, Object> body = restTemplate.exchange(url, HttpMethod.GET, entity,
                    new ParameterizedTypeReference<Map<String, Object>>() {}).getBody();
            if (body == null) {
                break;
            }

            // Le nom de la liste dépend de PageResponse : "content" ou "items"
            Object list = body.containsKey("content") ? body.get("content") : body.get("items");
            if (!(list instanceof List<?> elements)) {
                break;
            }
            for (Object element : elements) {
                if (element instanceof Map<?, ?> map) {
                    all.add((Map<String, Object>) map);
                }
            }

            Object pages = body.get("totalPages");
            totalPages = pages instanceof Number n ? n.intValue() : 1;
            page++;
        }
        return all;
    }

    private HttpHeaders authHeaders(String jwtToken) {
        HttpHeaders headers = new HttpHeaders();
        headers.set("Authorization", "Bearer " + jwtToken);
        return headers;
    }
}