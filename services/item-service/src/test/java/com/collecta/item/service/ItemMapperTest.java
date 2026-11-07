package com.collecta.item.service;

import org.junit.jupiter.api.Test;
import tools.jackson.databind.json.JsonMapper;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ItemMapperTest {

    private final ItemMapper mapper = new ItemMapper(JsonMapper.builder().build());

    @Test
    void metadata_roundTrip() {
        String json = mapper.metadataToJson(Map.of("isbn", "978-2-266-32041-5", "pages", 896));

        Map<String, Object> back = mapper.metadataFromJson(json);

        assertEquals("978-2-266-32041-5", back.get("isbn"));
        assertEquals(896, back.get("pages"));
    }

    @Test
    void nullOrBlankMetadata_becomesEmptyMap() {
        assertEquals("{}", mapper.metadataToJson(null));
        assertTrue(mapper.metadataFromJson(null).isEmpty());
        assertTrue(mapper.metadataFromJson(" ").isEmpty());
    }
}
