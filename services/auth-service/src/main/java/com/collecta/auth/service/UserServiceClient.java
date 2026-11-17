package com.collecta.auth.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.web.reactive.function.client.WebClient;

import java.util.Map;
import java.util.UUID;

@Service
@RequiredArgsConstructor
@Slf4j
public class UserServiceClient {

    private final WebClient.Builder webClientBuilder;

    @Value("${user-service.url:http://localhost:8081}")
    private String userServiceUrl;

    public void createProfile(UUID userId, String email, String username) {
        try {
            webClientBuilder.build()
                    .post()
                    .uri(userServiceUrl + "/api/v1/users")
                    .bodyValue(Map.of(
                            "userId", userId.toString(),
                            "email", email,
                            "username", username
                    ))
                    .retrieve()
                    .bodyToMono(Void.class)
                    .block();  // Bloquant pour simplifier (en prod on utiliserait subscribe)
            
            log.info("Profile created for user {} ({})", userId, email);
        } catch (Exception e) {
            // Dégradation douce : on log l'erreur mais on ne rollback pas
            log.warn("Failed to create profile for user {} ({}): {}", userId, email, e.getMessage());
        }
    }
}