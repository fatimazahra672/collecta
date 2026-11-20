package com.collecta.media.dto;

import java.util.UUID;

public record PublicMediaResponse(
        UUID id,
        String objectKey,
        String contentType,
        Long size,
        String thumbnailSmallUrl,
        String thumbnailLargeUrl) {
}
