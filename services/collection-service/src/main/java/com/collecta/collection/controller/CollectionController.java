package com.collecta.collection.controller;

import com.collecta.collection.dto.CollectionRequest;
import com.collecta.collection.dto.CollectionResponse;
import com.collecta.collection.dto.CollectionUpdateRequest;
import com.collecta.collection.dto.PageResponse;
import com.collecta.collection.dto.ShareResponse;
import com.collecta.collection.service.CollectionService;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.net.URI;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/collections")
public class CollectionController {

    private final CollectionService service;

    public CollectionController(CollectionService service) {
        this.service = service;
    }

    @GetMapping
    public PageResponse<CollectionResponse> list(@AuthenticationPrincipal Jwt jwt,
                                                 @RequestParam(required = false) String q,
                                                 @RequestParam(defaultValue = "0") int page,
                                                 @RequestParam(defaultValue = "20") int size) {
        return service.list(userId(jwt), q, page, size);
    }

    @PostMapping
    public ResponseEntity<CollectionResponse> create(@AuthenticationPrincipal Jwt jwt,
                                                     @Valid @RequestBody CollectionRequest request) {
        CollectionResponse created = service.create(userId(jwt), request);
        return ResponseEntity.created(URI.create("/api/v1/collections/" + created.id())).body(created);
    }

    @GetMapping("/{id}")
    public CollectionResponse get(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID id) {
        return service.get(userId(jwt), id);
    }

    @PatchMapping("/{id}")
    public CollectionResponse update(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID id,
                                     @Valid @RequestBody CollectionUpdateRequest request) {
        return service.update(userId(jwt), id, request);
    }

    @PutMapping("/{id}")
    public CollectionResponse replace(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID id,
                                      @Valid @RequestBody CollectionRequest request) {
        return service.replace(userId(jwt), id, request);
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID id) {
        service.delete(userId(jwt), id);
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/{id}/share")
    public ShareResponse share(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID id) {
        return service.share(userId(jwt), id);
    }

    @DeleteMapping("/{id}/share")
    public ResponseEntity<Void> revokeShare(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID id) {
        service.revokeShare(userId(jwt), id);
        return ResponseEntity.noContent().build();
    }

    /** L'identifiant de l'utilisateur est le "sub" du JWT emis par auth-service. */
    private static UUID userId(Jwt jwt) {
        return UUID.fromString(jwt.getSubject());
    }
}
