package com.collecta.item.dto;

import java.util.List;
import java.util.Map;
import java.util.UUID;

/** Vue publique d'un element : sans notes personnelles ni identifiant du proprietaire. */
public record PublicItemResponse(
        UUID id,
        String title,
        String subtitle,
        String creator,
        UUID coverMediaId,
        Integer rating,
        Map<String, Object> metadata,
        List<String> tags) {
}
