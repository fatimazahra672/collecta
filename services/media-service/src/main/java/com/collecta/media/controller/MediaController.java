package com.collecta.media.controller;

import com.collecta.media.dto.MediaResponse;
import com.collecta.media.dto.UploadUrlResponse;
import com.collecta.media.service.MediaService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.util.UUID;

@RestController
@RequestMapping("/api/v1/media")
@RequiredArgsConstructor
public class MediaController {

    private final MediaService mediaService;

    @PostMapping("/upload-url")
    public ResponseEntity<UploadUrlResponse> getUploadUrl(
            @RequestHeader("X-User-Id") UUID ownerId,
            @RequestParam String contentType) throws Exception {
        return ResponseEntity.ok(mediaService.generateUploadUrl(ownerId, contentType));
    }

    @PostMapping("/upload")
    public ResponseEntity<MediaResponse> upload(
            @RequestHeader("X-User-Id") UUID ownerId,
            @RequestParam("file") MultipartFile file) throws Exception {
        return ResponseEntity.ok(mediaService.uploadAndProcess(ownerId, file));
    }

    @GetMapping("/{id}")
    public ResponseEntity<MediaResponse> getMedia(
            @RequestHeader("X-User-Id") UUID ownerId,
            @PathVariable UUID id) throws Exception {
        return ResponseEntity.ok(mediaService.getMedia(id, ownerId));
    }
}