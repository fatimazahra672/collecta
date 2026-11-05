package com.collecta.auth.controller;

import java.util.UUID;

import org.springframework.http.ResponseEntity;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.collecta.auth.dto.AuthResponse;
import com.collecta.auth.dto.LoginRequest;
import com.collecta.auth.dto.RegisterRequest;
import com.collecta.auth.entity.Credential;
import com.collecta.auth.repository.CredentialRepository;
import com.collecta.auth.service.JwtService;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;

@RestController
@RequestMapping("/api/v1/auth")
@RequiredArgsConstructor
public class AuthController {

    private final CredentialRepository credentialRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;

    @PostMapping("/register")
    public ResponseEntity<AuthResponse> register(@Valid @RequestBody RegisterRequest request) {
        if (credentialRepository.findByEmail(request.email()).isPresent()) {
            return ResponseEntity.badRequest().build();
        }

        UUID userId = UUID.randomUUID();
        Credential credential = Credential.builder()
                .userId(userId)
                .email(request.email())
                .passwordHash(passwordEncoder.encode(request.password()))
                .build();

        credentialRepository.save(credential);
        String token = jwtService.generateToken(userId, credential.getRole());
        return ResponseEntity.ok(new AuthResponse(token));
    }
        @PostMapping("/login")
    public ResponseEntity<AuthResponse> login(@Valid @RequestBody LoginRequest request) {
        // 1. Chercher l'utilisateur par email
        Credential credential = credentialRepository.findByEmail(request.email())
                .orElseThrow(() -> new RuntimeException("Identifiants invalides"));

        // 2. Vérifier le mot de passe avec BCrypt
        if (!passwordEncoder.matches(request.password(), credential.getPasswordHash())) {
            return ResponseEntity.status(401).build();
        }

        // 3. Générer le token JWT
        String token = jwtService.generateToken(credential.getUserId(), credential.getRole());
        return ResponseEntity.ok(new AuthResponse(token));
    }
}