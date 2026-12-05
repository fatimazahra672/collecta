package com.collecta.collection.dto;

import com.collecta.collection.entity.Collection;

import java.time.Instant;
import java.util.UUID;

/** Vue privee (proprietaire). */
public record CollectionResponse(
        UUID id,
        String name,
        String description,
        String type,
        boolean isPublic,
        String shareToken,
        UUID coverItemId,
        UUID coverMediaId,
        Instant createdAt,
        Instant updatedAt) {

    public static CollectionResponse from(Collection c) {
        return new CollectionResponse(c.getId(), c.getName(), c.getDescription(), c.getType(),
                c.isPublicAccess(), c.getShareToken(), c.getCoverItemId(), c.getCoverMediaId(),
                c.getCreatedAt(), c.getUpdatedAt());
    }
}
