package com.collecta.item.service;

import com.collecta.item.dto.ItemResponse;
import com.collecta.item.dto.PublicItemResponse;
import com.collecta.item.entity.Item;
import com.collecta.item.entity.Tag;
import org.springframework.stereotype.Component;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.json.JsonMapper;

import java.util.Comparator;
import java.util.List;
import java.util.Map;

/** Conversion entite <-> DTO. Gere aussi la (de)serialisation de la colonne JSONB "metadata". */
@Component
public class ItemMapper {

    private static final TypeReference<Map<String, Object>> MAP_TYPE = new TypeReference<>() {
    };

    private final JsonMapper jsonMapper;

    public ItemMapper(JsonMapper jsonMapper) {
        this.jsonMapper = jsonMapper;
    }

    public String metadataToJson(Map<String, Object> metadata) {
        return jsonMapper.writeValueAsString(metadata == null ? Map.of() : metadata);
    }

    public Map<String, Object> metadataFromJson(String json) {
        if (json == null || json.isBlank()) {
            return Map.of();
        }
        return jsonMapper.readValue(json, MAP_TYPE);
    }

    public ItemResponse toResponse(Item i) {
        return new ItemResponse(i.getId(), i.getCollectionId(), i.getTitle(), i.getSubtitle(), i.getCreator(),
                i.getCoverMediaId(), i.getRating(), i.getStatus(), i.getNotes(),
                metadataFromJson(i.getMetadata()), tagNames(i), i.getCreatedAt(), i.getUpdatedAt());
    }

    public PublicItemResponse toPublicResponse(Item i) {
        return new PublicItemResponse(i.getId(), i.getTitle(), i.getSubtitle(), i.getCreator(),
                i.getCoverMediaId(), i.getRating(), metadataFromJson(i.getMetadata()), tagNames(i));
    }

    private static List<String> tagNames(Item i) {
        return i.getTags().stream().map(Tag::getName).sorted(Comparator.naturalOrder()).toList();
    }
}
