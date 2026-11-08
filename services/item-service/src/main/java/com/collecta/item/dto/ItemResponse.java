package com.collecta.item.dto;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;

public record ItemResponse(
        UUID id,
        UUID collectionId,
        String title,
        String subtitle,
        String creator,
        UUID coverMediaId,
        Integer rating,
        String status,
        String notes,
        Map<String, Object> metadata,
        List<String> tags,
        Instant createdAt,
        Instant updatedAt) {
}
