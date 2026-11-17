package com.collecta.user.service;

import com.collecta.user.dto.CreateProfileRequest;
import com.collecta.user.dto.ProfileResponse;
import com.collecta.user.dto.UpdateProfileRequest;
import com.collecta.user.entity.Profile;
import com.collecta.user.repository.ProfileRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

@Service
@RequiredArgsConstructor
public class ProfileService {

    private final ProfileRepository profileRepository;

    @Transactional
    public ProfileResponse createProfile(CreateProfileRequest request) {
        var existingProfile = profileRepository.findById(request.userId());
        if (existingProfile.isPresent()) {
            return toResponse(existingProfile.get());
        }
        if (profileRepository.existsByUsername(request.username())) {
            throw new RuntimeException("Username already taken");
        }

        Profile profile = Profile.builder()
                .id(request.userId())
                .username(request.username())
                .email(request.email())
                .build();

        profileRepository.save(profile);
        return toResponse(profile);
    }

    public ProfileResponse getProfile(UUID userId) {
        return profileRepository.findById(userId)
                .map(this::toResponse)
                .orElseThrow(() -> new RuntimeException("Profile not found"));
    }

    @Transactional
    public ProfileResponse updateProfile(UUID userId, UpdateProfileRequest request) {
        Profile profile = profileRepository.findById(userId)
                .orElseThrow(() -> new RuntimeException("Profile not found"));

        if (request.username() != null && !request.username().equals(profile.getUsername())) {
            if (profileRepository.existsByUsername(request.username())) {
                throw new RuntimeException("Username already taken");
            }
            profile.setUsername(request.username());
        }
        if (request.email() != null) {
            profile.setEmail(request.email());
        }

        profileRepository.save(profile);
        return toResponse(profile);
    }

    @Transactional
    public void deleteProfile(UUID userId) {
        if (!profileRepository.existsById(userId)) {
            throw new RuntimeException("Profile not found");
        }
        profileRepository.deleteById(userId);
    }

    @Transactional
    public ProfileResponse updateAvatar(UUID userId, UUID mediaId) {
        Profile profile = profileRepository.findById(userId)
                .orElseThrow(() -> new RuntimeException("Profile not found"));
        profile.setAvatarMediaId(mediaId);
        profileRepository.save(profile);
        return toResponse(profile);
    }

    private ProfileResponse toResponse(Profile profile) {
        return new ProfileResponse(
                profile.getId(),
                profile.getUsername(),
                profile.getEmail(),
                profile.getAvatarMediaId(),
                profile.getCreatedAt(),
                profile.getUpdatedAt()
        );
    }
}