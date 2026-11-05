package com.collecta.auth.service;

import com.collecta.auth.entity.RefreshToken;
import com.collecta.auth.repository.RefreshTokenRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.MockitoAnnotations;

import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

class RefreshTokenServiceTest {

    @Mock
    private RefreshTokenRepository refreshTokenRepository;

    @InjectMocks
    private RefreshTokenService refreshTokenService;

    private final UUID userId = UUID.randomUUID();

    @BeforeEach
    void setUp() {
        MockitoAnnotations.openMocks(this);
    }

    @Test
    void createRefreshToken_shouldReturnRawTokenAndSaveHash() {
        // Arrange
        when(refreshTokenRepository.save(any(RefreshToken.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        // Act
        String rawToken = refreshTokenService.createRefreshToken(userId);

        // Assert
        assertNotNull(rawToken);
        assertFalse(rawToken.isEmpty());
        verify(refreshTokenRepository, times(1)).save(any(RefreshToken.class));
    }

    @Test
    void verifyExpiration_shouldReturnTokenIfValid() {
        RefreshToken token = RefreshToken.builder()
                .userId(userId)
                .tokenHash("hash")
                .expiresAt(Instant.now().plusSeconds(3600)) // pas expiré
                .revoked(false)
                .build();

        RefreshToken result = refreshTokenService.verifyExpiration(token);
        assertNotNull(result);
        assertFalse(result.isRevoked());
    }

    @Test
    void verifyExpiration_shouldThrowIfRevoked() {
        RefreshToken token = RefreshToken.builder()
                .userId(userId)
                .tokenHash("hash")
                .expiresAt(Instant.now().plusSeconds(3600))
                .revoked(true)
                .build();

        RuntimeException ex = assertThrows(RuntimeException.class,
                () -> refreshTokenService.verifyExpiration(token));
        assertEquals("Refresh token is revoked", ex.getMessage());
    }

    @Test
    void verifyExpiration_shouldThrowAndDeleteIfExpired() {
        RefreshToken token = RefreshToken.builder()
                .userId(userId)
                .tokenHash("hash")
                .expiresAt(Instant.now().minusSeconds(3600)) // expiré
                .revoked(false)
                .build();

        RuntimeException ex = assertThrows(RuntimeException.class,
                () -> refreshTokenService.verifyExpiration(token));
        assertTrue(ex.getMessage().contains("expired"));
        verify(refreshTokenRepository, times(1)).delete(token);
    }

    @Test
    void findByToken_shouldReturnTokenIfExists() {
        RefreshToken token = RefreshToken.builder()
                .userId(userId)
                .tokenHash("somehash")
                .expiresAt(Instant.now().plusSeconds(3600))
                .revoked(false)
                .build();

        when(refreshTokenRepository.findByTokenHash(anyString()))
                .thenReturn(Optional.of(token));

        Optional<RefreshToken> result = refreshTokenService.findByToken("rawToken");
        assertTrue(result.isPresent());
        assertEquals(userId, result.get().getUserId());
    }

    @Test
    void revokeToken_shouldSetRevokedTrue() {
        RefreshToken token = RefreshToken.builder()
                .userId(userId)
                .tokenHash("hash")
                .expiresAt(Instant.now().plusSeconds(3600))
                .revoked(false)
                .build();

        when(refreshTokenRepository.save(any(RefreshToken.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        refreshTokenService.revokeToken(token);

        assertTrue(token.isRevoked());
        verify(refreshTokenRepository, times(1)).save(token);
    }
}