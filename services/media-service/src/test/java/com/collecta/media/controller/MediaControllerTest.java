package com.collecta.media.controller;

import com.collecta.media.dto.MediaResponse;
import com.collecta.media.service.MediaService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.MockitoAnnotations;
import org.springframework.http.ResponseEntity;

import java.time.Instant;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;

class MediaControllerTest {

    @Mock
    private MediaService mediaService;

    @InjectMocks
    private MediaController mediaController;

    private final UUID ownerId = UUID.randomUUID();
    private final UUID mediaId = UUID.randomUUID();

    @BeforeEach
    void setUp() {
        MockitoAnnotations.openMocks(this);
    }

    @Test
    void getMedia_shouldReturn200() throws Exception {
        MediaResponse response = new MediaResponse(
                mediaId, ownerId, "originals/owner/id.jpg", "image/jpeg", 12345L,
                "http://localhost:9000/thumbnails/small.jpg",
                "http://localhost:9000/thumbnails/large.jpg",
                Instant.now()
        );
        when(mediaService.getMedia(eq(mediaId), eq(ownerId))).thenReturn(response);

        ResponseEntity<MediaResponse> result = mediaController.getMedia(ownerId, mediaId);

        assertEquals(200, result.getStatusCode().value());
        assertNotNull(result.getBody());
        assertEquals(mediaId, result.getBody().id());
    }
}