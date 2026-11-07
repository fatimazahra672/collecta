package com.collecta.user.dto;

import java.time.Instant;
import java.util.UUID;

public record ProfileResponse(
    UUID id,
    String username,
    String email,
    UUID avatarMediaId,
    Instant createdAt,
    Instant updatedAt
) {}