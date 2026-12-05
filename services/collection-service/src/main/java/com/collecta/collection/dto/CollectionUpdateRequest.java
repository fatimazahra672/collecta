package com.collecta.collection.dto;

import jakarta.validation.constraints.Size;

import java.util.UUID;

/** PATCH : un champ absent (null) reste inchange. */
public record CollectionUpdateRequest(
        @Size(min = 1, max = 120) String name,
        @Size(max = 2000) String description,
        @Size(min = 1, max = 32) String type,
        UUID coverItemId,
        UUID coverMediaId) {
}
