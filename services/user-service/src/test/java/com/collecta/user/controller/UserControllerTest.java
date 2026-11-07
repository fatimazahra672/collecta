package com.collecta.user.controller;

import com.collecta.user.dto.CreateProfileRequest;
import com.collecta.user.dto.ProfileResponse;
import com.collecta.user.dto.UpdateProfileRequest;
import com.collecta.user.service.ProfileService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.MockitoAnnotations;
import org.springframework.http.ResponseEntity;

import java.time.Instant;
import java.util.Map;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

class UserControllerTest {

    @Mock
    private ProfileService profileService;

    @InjectMocks
    private UserController userController;

    private final UUID userId = UUID.randomUUID();
    private ProfileResponse profileResponse;

    @BeforeEach
    void setUp() {
        MockitoAnnotations.openMocks(this);
        profileResponse = new ProfileResponse(
                userId, "aya", "aya@collecta.com", null, Instant.now(), Instant.now()
        );
    }

    @Test
    void createProfile_shouldReturn200() {
        CreateProfileRequest request = new CreateProfileRequest(userId, "aya@collecta.com", "aya");
        when(profileService.createProfile(any())).thenReturn(profileResponse);

        ResponseEntity<ProfileResponse> response = userController.createProfile(request);

        assertEquals(200, response.getStatusCode().value());
        assertNotNull(response.getBody());
        assertEquals("aya", response.getBody().username());
    }

    @Test
    void getMyProfile_shouldReturn200() {
        when(profileService.getProfile(userId)).thenReturn(profileResponse);

        ResponseEntity<ProfileResponse> response = userController.getMyProfile(userId);

        assertEquals(200, response.getStatusCode().value());
        assertNotNull(response.getBody());
        assertEquals(userId, response.getBody().id());
    }

    @Test
    void updateMyProfile_shouldReturn200() {
        UpdateProfileRequest request = new UpdateProfileRequest("aya_updated", null);
        ProfileResponse updated = new ProfileResponse(
                userId, "aya_updated", "aya@collecta.com", null, Instant.now(), Instant.now()
        );
        when(profileService.updateProfile(eq(userId), any())).thenReturn(updated);

        ResponseEntity<ProfileResponse> response = userController.updateMyProfile(userId, request);

        assertEquals(200, response.getStatusCode().value());
        assertEquals("aya_updated", response.getBody().username());
    }

    @Test
    void deleteMyProfile_shouldReturn204() {
        doNothing().when(profileService).deleteProfile(userId);

        ResponseEntity<Void> response = userController.deleteMyProfile(userId);

        assertEquals(204, response.getStatusCode().value());
        verify(profileService, times(1)).deleteProfile(userId);
    }

    @Test
    void updateAvatar_shouldReturn200() {
        UUID mediaId = UUID.randomUUID();
        ProfileResponse withAvatar = new ProfileResponse(
                userId, "aya", "aya@collecta.com", mediaId, Instant.now(), Instant.now()
        );
        when(profileService.updateAvatar(eq(userId), eq(mediaId))).thenReturn(withAvatar);

        ResponseEntity<ProfileResponse> response = userController.updateAvatar(
                userId, Map.of("mediaId", mediaId.toString())
        );

        assertEquals(200, response.getStatusCode().value());
        assertEquals(mediaId, response.getBody().avatarMediaId());
    }
}