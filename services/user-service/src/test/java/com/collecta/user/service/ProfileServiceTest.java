package com.collecta.user.service;

import com.collecta.user.dto.CreateProfileRequest;
import com.collecta.user.dto.ProfileResponse;
import com.collecta.user.dto.UpdateProfileRequest;
import com.collecta.user.entity.Profile;
import com.collecta.user.repository.ProfileRepository;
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

class ProfileServiceTest {

    @Mock
    private ProfileRepository profileRepository;

    @InjectMocks
    private ProfileService profileService;

    private final UUID userId = UUID.randomUUID();
    private Profile profile;

    @BeforeEach
    void setUp() {
        MockitoAnnotations.openMocks(this);
        profile = Profile.builder()
                .id(userId)
                .username("aya")
                .email("aya@collecta.com")
                .createdAt(Instant.now())
                .updatedAt(Instant.now())
                .build();
    }

    // ---------- CREATE ----------

    @Test
    void createProfile_shouldReturnProfileResponse() {
        CreateProfileRequest request = new CreateProfileRequest(userId, "aya@collecta.com", "aya");
        when(profileRepository.existsById(userId)).thenReturn(false);
        when(profileRepository.existsByUsername("aya")).thenReturn(false);
        when(profileRepository.save(any(Profile.class))).thenAnswer(i -> i.getArgument(0));

        ProfileResponse response = profileService.createProfile(request);

        assertNotNull(response);
        assertEquals(userId, response.id());
        assertEquals("aya", response.username());
        assertEquals("aya@collecta.com", response.email());
        verify(profileRepository, times(1)).save(any(Profile.class));
    }

    @Test
    void createProfile_shouldThrowIfUserExists() {
        CreateProfileRequest request = new CreateProfileRequest(userId, "aya@collecta.com", "aya");
        when(profileRepository.existsById(userId)).thenReturn(true);

        RuntimeException ex = assertThrows(RuntimeException.class,
                () -> profileService.createProfile(request));
        assertEquals("Profile already exists for this user", ex.getMessage());
        verify(profileRepository, never()).save(any());
    }

    @Test
    void createProfile_shouldThrowIfUsernameTaken() {
        CreateProfileRequest request = new CreateProfileRequest(userId, "aya@collecta.com", "aya");
        when(profileRepository.existsById(userId)).thenReturn(false);
        when(profileRepository.existsByUsername("aya")).thenReturn(true);

        RuntimeException ex = assertThrows(RuntimeException.class,
                () -> profileService.createProfile(request));
        assertEquals("Username already taken", ex.getMessage());
        verify(profileRepository, never()).save(any());
    }

    // ---------- GET ----------

    @Test
    void getProfile_shouldReturnProfile() {
        when(profileRepository.findById(userId)).thenReturn(Optional.of(profile));

        ProfileResponse response = profileService.getProfile(userId);

        assertNotNull(response);
        assertEquals("aya", response.username());
    }

    @Test
    void getProfile_shouldThrowIfNotFound() {
        when(profileRepository.findById(userId)).thenReturn(Optional.empty());

        RuntimeException ex = assertThrows(RuntimeException.class,
                () -> profileService.getProfile(userId));
        assertEquals("Profile not found", ex.getMessage());
    }

    // ---------- UPDATE ----------

    @Test
    void updateProfile_shouldUpdateUsername() {
        UpdateProfileRequest request = new UpdateProfileRequest("aya_updated", null);
        when(profileRepository.findById(userId)).thenReturn(Optional.of(profile));
        when(profileRepository.existsByUsername("aya_updated")).thenReturn(false);
        when(profileRepository.save(any(Profile.class))).thenAnswer(i -> i.getArgument(0));

        ProfileResponse response = profileService.updateProfile(userId, request);

        assertEquals("aya_updated", response.username());
        assertEquals("aya@collecta.com", response.email()); // inchangé
    }

    @Test
    void updateProfile_shouldUpdateEmail() {
        UpdateProfileRequest request = new UpdateProfileRequest(null, "newemail@collecta.com");
        when(profileRepository.findById(userId)).thenReturn(Optional.of(profile));
        when(profileRepository.save(any(Profile.class))).thenAnswer(i -> i.getArgument(0));

        ProfileResponse response = profileService.updateProfile(userId, request);

        assertEquals("aya", response.username()); // inchangé
        assertEquals("newemail@collecta.com", response.email());
    }

    @Test
    void updateProfile_shouldThrowIfNewUsernameTaken() {
        UpdateProfileRequest request = new UpdateProfileRequest("taken", null);
        when(profileRepository.findById(userId)).thenReturn(Optional.of(profile));
        when(profileRepository.existsByUsername("taken")).thenReturn(true);

        RuntimeException ex = assertThrows(RuntimeException.class,
                () -> profileService.updateProfile(userId, request));
        assertEquals("Username already taken", ex.getMessage());
    }

    @Test
    void updateProfile_shouldThrowIfNotFound() {
        UpdateProfileRequest request = new UpdateProfileRequest("new", null);
        when(profileRepository.findById(userId)).thenReturn(Optional.empty());

        RuntimeException ex = assertThrows(RuntimeException.class,
                () -> profileService.updateProfile(userId, request));
        assertEquals("Profile not found", ex.getMessage());
    }

    // ---------- DELETE ----------

    @Test
    void deleteProfile_shouldCallRepository() {
        when(profileRepository.existsById(userId)).thenReturn(true);

        profileService.deleteProfile(userId);

        verify(profileRepository, times(1)).deleteById(userId);
    }

    @Test
    void deleteProfile_shouldThrowIfNotFound() {
        when(profileRepository.existsById(userId)).thenReturn(false);

        RuntimeException ex = assertThrows(RuntimeException.class,
                () -> profileService.deleteProfile(userId));
        assertEquals("Profile not found", ex.getMessage());
    }

    // ---------- AVATAR ----------

    @Test
    void updateAvatar_shouldSetAvatarId() {
        UUID mediaId = UUID.randomUUID();
        when(profileRepository.findById(userId)).thenReturn(Optional.of(profile));
        when(profileRepository.save(any(Profile.class))).thenAnswer(i -> i.getArgument(0));

        ProfileResponse response = profileService.updateAvatar(userId, mediaId);

        assertEquals(mediaId, response.avatarMediaId());
    }
}