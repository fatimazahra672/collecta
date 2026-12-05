package com.collecta.collection.dto;

import com.collecta.collection.entity.Collection;

import java.util.UUID;

/** Vue publique : AUCUNE donnee privee (pas d'owner_id, pas de share_token). */
public record PublicCollectionResponse(
        UUID id,
        String name,
        String description,
        String type,
        UUID coverItemId,
        UUID coverMediaId) {

    public static PublicCollectionResponse from(Collection c) {
        return new PublicCollectionResponse(c.getId(), c.getName(), c.getDescription(), c.getType(),
                c.getCoverItemId(), c.getCoverMediaId());
    }
}
