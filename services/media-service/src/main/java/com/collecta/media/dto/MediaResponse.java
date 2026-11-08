package com.collecta.media.dto;

import java.time.Instant;
import java.util.UUID;

public record MediaResponse(
    UUID id,
    UUID ownerId,
    String objectKey,
    String contentType,
    Long size,
    String thumbnailSmallUrl,
    String thumbnailLargeUrl,
    Instant createdAt
) {}