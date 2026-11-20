package com.collecta.media.controller;

import com.collecta.media.dto.PublicMediaResponse;
import com.collecta.media.service.MediaService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

@RestController
@RequestMapping("/api/v1/public/media")
@RequiredArgsConstructor
public class PublicMediaController {

    private final MediaService mediaService;

    @GetMapping("/{id}")
    public ResponseEntity<PublicMediaResponse> get(@PathVariable UUID id) throws Exception {
        return ResponseEntity.ok(mediaService.getPublicMedia(id));
    }
}
