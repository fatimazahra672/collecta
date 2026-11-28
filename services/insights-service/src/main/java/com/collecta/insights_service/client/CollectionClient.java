package com.collecta.insights_service.client;

import org.springframework.stereotype.Component;
import org.springframework.web.client.RestTemplate;

@Component
public class CollectionClient {

    private final RestTemplate restTemplate;

    public CollectionClient(RestTemplate restTemplate) {
        this.restTemplate = restTemplate;
    }

    public long countCollections(String jwtToken) {
        String url = "http://collection-service:8082/api/v1/collections/count";
        // On ajoute le header Authorization avec le token JWT
        org.springframework.http.HttpHeaders headers = new org.springframework.http.HttpHeaders();
        headers.set("Authorization", "Bearer " + jwtToken);
        org.springframework.http.HttpEntity<String> entity = new org.springframework.http.HttpEntity<>(headers);

        org.springframework.http.ResponseEntity<Long> response = restTemplate.exchange(
                url,
                org.springframework.http.HttpMethod.GET,
                entity,
                Long.class
        );
        return response.getBody() != null ? response.getBody() : 0L;
    }
}