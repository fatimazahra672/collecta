package com.collecta.auth.service;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.core.io.ClassPathResource;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class JwtServiceTest {

    private JwtService jwtService;
    private final UUID userId = UUID.randomUUID();
    private final String role = "USER";

    @BeforeEach
    void setUp() throws Exception {
        // On charge les vraies clés depuis les ressources
        jwtService = new JwtService(
                new ClassPathResource("keys/private.pem"),
                new ClassPathResource("keys/public.pem")
        );
    }

    @Test
    void generateToken_shouldReturnValidJwt() {
        String token = jwtService.generateToken(userId, role);
        assertNotNull(token);
        assertFalse(token.isEmpty());
        // Un JWT a 3 parties séparées par des points
        assertEquals(3, token.split("\\.").length);
    }

    @Test
    void extractUsername_shouldReturnUserId() {
        String token = jwtService.generateToken(userId, role);
        String extractedSubject = jwtService.extractUsername(token);
        assertEquals(userId.toString(), extractedSubject);
    }

    @Test
    void extractClaim_shouldReturnRole() {
        String token = jwtService.generateToken(userId, role);
        String extractedRole = jwtService.extractClaim(token, claims -> claims.get("role", String.class));
        assertEquals(role, extractedRole);
    }
}