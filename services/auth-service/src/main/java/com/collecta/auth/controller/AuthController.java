package com.collecta.auth.controller;

import com.collecta.auth.dto.AuthResponse;
import com.collecta.auth.dto.RegisterRequest;
import com.collecta.auth.entity.Credential;
import com.collecta.auth.repository.CredentialRepository;
import com.collecta.auth.service.JwtService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.web.bind.annotation.*;

import java.util.UUID;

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
}