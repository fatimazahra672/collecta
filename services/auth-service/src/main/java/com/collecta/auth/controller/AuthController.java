package com.collecta.auth.controller;

import java.util.Map;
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
import com.collecta.auth.service.RefreshTokenService;
import com.collecta.auth.service.UserServiceClient;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;

@RestController
@RequestMapping("/api/v1/auth")
@RequiredArgsConstructor
public class AuthController {

    private final CredentialRepository credentialRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;
    private final RefreshTokenService refreshTokenService;
    private final UserServiceClient userServiceClient;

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
        
        // 👇 NOUVEAU : Appel à user-service pour créer le profil
        // On génère un username par défaut (partie avant le @)
        String defaultUsername = request.email().split("@")[0];
        userServiceClient.createProfile(userId, request.email(), defaultUsername);
        
        String accessToken = jwtService.generateToken(userId, credential.getRole());
        String refreshToken = refreshTokenService.createRefreshToken(userId);
        
        return ResponseEntity.ok(new AuthResponse(accessToken, refreshToken));
    }

    @PostMapping("/login")
    public ResponseEntity<AuthResponse> login(@Valid @RequestBody LoginRequest request) {
        Credential credential = credentialRepository.findByEmail(request.email())
                .orElseThrow(() -> new RuntimeException("Identifiants invalides"));

        if (!passwordEncoder.matches(request.password(), credential.getPasswordHash())) {
            return ResponseEntity.status(401).build();
        }

        String defaultUsername = credential.getEmail().split("@")[0];
        userServiceClient.createProfile(credential.getUserId(), credential.getEmail(), defaultUsername);

        String accessToken = jwtService.generateToken(credential.getUserId(), credential.getRole());
        String refreshToken = refreshTokenService.createRefreshToken(credential.getUserId());
        
        return ResponseEntity.ok(new AuthResponse(accessToken, refreshToken));
    }

    @PostMapping("/refresh")
    public ResponseEntity<AuthResponse> refresh(@RequestBody Map<String, String> body) {
        String requestRefreshToken = body.get("refreshToken");
        if (requestRefreshToken == null) {
            return ResponseEntity.badRequest().build();
        }

        return refreshTokenService.findByToken(requestRefreshToken)
                .map(refreshTokenService::verifyExpiration)
                .map(token -> {
                    // On récupère l'utilisateur pour générer un nouveau JWT
                    Credential credential = credentialRepository.findById(token.getUserId())
                            .orElseThrow(() -> new RuntimeException("User not found"));
                    
                    String newAccessToken = jwtService.generateToken(credential.getUserId(), credential.getRole());
                    return ResponseEntity.ok(new AuthResponse(newAccessToken, requestRefreshToken));
                })
                .orElseThrow(() -> new RuntimeException("Refresh token is not in database!"));
    }

    @PostMapping("/logout")
    public ResponseEntity<Void> logout(@RequestBody Map<String, String> body) {
        String requestRefreshToken = body.get("refreshToken");
        if (requestRefreshToken == null) {
            return ResponseEntity.badRequest().build();
        }

        refreshTokenService.findByToken(requestRefreshToken)
                .ifPresent(refreshTokenService::revokeToken);

        return ResponseEntity.ok().build();
    }
}