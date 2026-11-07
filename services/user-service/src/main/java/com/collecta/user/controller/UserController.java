package com.collecta.user.controller;

import com.collecta.user.dto.CreateProfileRequest;
import com.collecta.user.dto.ProfileResponse;
import com.collecta.user.dto.UpdateProfileRequest;
import com.collecta.user.service.ProfileService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.Map;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/users")
@RequiredArgsConstructor
public class UserController {

    private final ProfileService profileService;

    @PostMapping
    public ResponseEntity<ProfileResponse> createProfile(@Valid @RequestBody CreateProfileRequest request) {
        return ResponseEntity.ok(profileService.createProfile(request));
    }

    @GetMapping("/me")
    public ResponseEntity<ProfileResponse> getMyProfile(@RequestHeader("X-User-Id") UUID userId) {
        return ResponseEntity.ok(profileService.getProfile(userId));
    }

    @PatchMapping("/me")
    public ResponseEntity<ProfileResponse> updateMyProfile(
            @RequestHeader("X-User-Id") UUID userId,
            @Valid @RequestBody UpdateProfileRequest request) {
        return ResponseEntity.ok(profileService.updateProfile(userId, request));
    }

    @DeleteMapping("/me")
    public ResponseEntity<Void> deleteMyProfile(@RequestHeader("X-User-Id") UUID userId) {
        profileService.deleteProfile(userId);
        return ResponseEntity.noContent().build();
    }

    @PatchMapping("/me/avatar")
    public ResponseEntity<ProfileResponse> updateAvatar(
            @RequestHeader("X-User-Id") UUID userId,
            @RequestBody Map<String, String> body) {
        UUID mediaId = UUID.fromString(body.get("mediaId"));
        return ResponseEntity.ok(profileService.updateAvatar(userId, mediaId));
    }
}