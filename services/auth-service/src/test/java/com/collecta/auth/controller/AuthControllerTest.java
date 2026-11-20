package com.collecta.auth.controller;

import com.collecta.auth.dto.AuthResponse;
import com.collecta.auth.dto.LoginRequest;
import com.collecta.auth.dto.RegisterRequest;
import com.collecta.auth.entity.Credential;
import com.collecta.auth.entity.RefreshToken;
import com.collecta.auth.repository.CredentialRepository;
import com.collecta.auth.service.JwtService;
import com.collecta.auth.service.RefreshTokenService;
import com.collecta.auth.service.UserServiceClient;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.MockitoAnnotations;
import org.springframework.http.ResponseEntity;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.time.Instant;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class AuthControllerTest {

    @Mock private CredentialRepository credentialRepository;
    @Mock private PasswordEncoder passwordEncoder;
    @Mock private JwtService jwtService;
    @Mock private RefreshTokenService refreshTokenService;
    @Mock private UserServiceClient userServiceClient;

    @InjectMocks
    private AuthController authController;

    private final UUID userId = UUID.randomUUID();
    private Credential credential;

    @BeforeEach
    void setUp() {
        MockitoAnnotations.openMocks(this);
        credential = Credential.builder()
                .id(UUID.randomUUID())
                .userId(userId)
                .email("aya@collecta.com")
                .passwordHash("$2a$10$hashedpassword")
                .role("USER")
                .failedAttempts(0)
                .build();
    }

    // ---------- REGISTER ----------

    @Test
    void register_shouldReturnTokens() {
        RegisterRequest request = new RegisterRequest("aya@collecta.com", "password123");
        when(credentialRepository.findByEmail(anyString())).thenReturn(Optional.empty());
        when(passwordEncoder.encode(anyString())).thenReturn("$2a$10$hashedpassword");
        when(jwtService.generateToken(any(UUID.class), anyString())).thenReturn("access.jwt.token");
        when(refreshTokenService.createRefreshToken(any(UUID.class))).thenReturn("refresh-raw-token");

        ResponseEntity<AuthResponse> response = authController.register(request);

        assertEquals(200, response.getStatusCode().value());
        assertNotNull(response.getBody());
        assertEquals("access.jwt.token", response.getBody().accessToken());
        assertEquals("refresh-raw-token", response.getBody().refreshToken());
        verify(credentialRepository, times(1)).save(any(Credential.class));
    }

    @Test
    void register_shouldReturn400IfEmailAlreadyExists() {
        RegisterRequest request = new RegisterRequest("aya@collecta.com", "password123");
        when(credentialRepository.findByEmail(anyString())).thenReturn(Optional.of(credential));

        ResponseEntity<AuthResponse> response = authController.register(request);

        assertEquals(400, response.getStatusCode().value());
        verify(credentialRepository, never()).save(any());
    }

    // ---------- LOGIN ----------

    @Test
    void login_shouldReturnTokensOnValidCredentials() {
        LoginRequest request = new LoginRequest("aya@collecta.com", "password123");
        when(credentialRepository.findByEmail(anyString())).thenReturn(Optional.of(credential));
        when(passwordEncoder.matches(anyString(), anyString())).thenReturn(true);
        when(jwtService.generateToken(any(UUID.class), anyString())).thenReturn("access.jwt.token");
        when(refreshTokenService.createRefreshToken(any(UUID.class))).thenReturn("refresh-raw-token");

        ResponseEntity<AuthResponse> response = authController.login(request);

        assertEquals(200, response.getStatusCode().value());
        assertNotNull(response.getBody());
        assertEquals("access.jwt.token", response.getBody().accessToken());
        verify(userServiceClient).createProfile(userId, credential.getEmail(), "aya");
    }

    @Test
    void login_shouldReturn401OnInvalidPassword() {
        LoginRequest request = new LoginRequest("aya@collecta.com", "wrong");
        when(credentialRepository.findByEmail(anyString())).thenReturn(Optional.of(credential));
        when(passwordEncoder.matches(anyString(), anyString())).thenReturn(false);

        ResponseEntity<AuthResponse> response = authController.login(request);

        assertEquals(401, response.getStatusCode().value());
    }

    @Test
    void login_shouldReturn401WhenEmailDoesNotExist() {
        LoginRequest request = new LoginRequest("unknown@collecta.com", "password123");
        when(credentialRepository.findByEmail(request.email())).thenReturn(Optional.empty());

        ResponseEntity<AuthResponse> response = authController.login(request);

        assertEquals(401, response.getStatusCode().value());
        verify(passwordEncoder, never()).matches(anyString(), anyString());
    }

    // ---------- REFRESH ----------

    @Test
    void refresh_shouldReturnNewAccessToken() {
        String rawToken = "raw-token";
        RefreshToken refreshToken = RefreshToken.builder()
                .userId(userId)
                .tokenHash("hash")
                .expiresAt(Instant.now().plusSeconds(3600))
                .revoked(false)
                .build();

        when(refreshTokenService.findByToken(rawToken)).thenReturn(Optional.of(refreshToken));
        when(refreshTokenService.verifyExpiration(any(RefreshToken.class))).thenReturn(refreshToken);
        when(credentialRepository.findById(userId)).thenReturn(Optional.of(credential));
        when(jwtService.generateToken(userId, "USER")).thenReturn("new.jwt.token");

        ResponseEntity<AuthResponse> response = authController.refresh(Map.of("refreshToken", rawToken));

        assertEquals(200, response.getStatusCode().value());
        assertNotNull(response.getBody());
        assertEquals("new.jwt.token", response.getBody().accessToken());
    }

    @Test
    void refresh_shouldReturn400IfNoTokenProvided() {
        ResponseEntity<AuthResponse> response = authController.refresh(Map.of());
        assertEquals(400, response.getStatusCode().value());
    }

    // ---------- LOGOUT ----------

    @Test
    void logout_shouldRevokeToken() {
        String rawToken = "raw-token";
        RefreshToken refreshToken = RefreshToken.builder()
                .userId(userId)
                .tokenHash("hash")
                .expiresAt(Instant.now().plusSeconds(3600))
                .revoked(false)
                .build();

        when(refreshTokenService.findByToken(rawToken)).thenReturn(Optional.of(refreshToken));
        doNothing().when(refreshTokenService).revokeToken(any(RefreshToken.class));

        ResponseEntity<Void> response = authController.logout(Map.of("refreshToken", rawToken));

        assertEquals(200, response.getStatusCode().value());
        verify(refreshTokenService, times(1)).revokeToken(refreshToken);
    }

    @Test
    void logout_shouldReturn400IfNoTokenProvided() {
        ResponseEntity<Void> response = authController.logout(Map.of());
        assertEquals(400, response.getStatusCode().value());
    }
}