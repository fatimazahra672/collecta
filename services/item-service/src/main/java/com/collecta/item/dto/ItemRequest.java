package com.collecta.item.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import java.util.List;
import java.util.Map;
import java.util.UUID;

public record ItemRequest(
        @NotBlank @Size(max = 255) String title,
        @Size(max = 255) String subtitle,
        @Size(max = 255) String creator,
        UUID coverMediaId,
        @Min(0) @Max(5) Integer rating,
        @Size(max = 32) String status,
        @Size(max = 10000) String notes,
        Map<String, Object> metadata,
        @Size(max = 20) List<@NotBlank @Size(max = 50) String> tags) {
}
