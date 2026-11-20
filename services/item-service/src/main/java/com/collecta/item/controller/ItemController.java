package com.collecta.item.controller;

import com.collecta.item.client.CollectionClient;
import com.collecta.item.dto.ItemRequest;
import com.collecta.item.dto.ItemResponse;
import com.collecta.item.dto.ItemUpdateRequest;
import com.collecta.item.dto.PageResponse;
import com.collecta.item.dto.CollectionItemCount;
import com.collecta.item.service.ItemService;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.bind.annotation.PutMapping;

import java.net.URI;
import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1")
public class ItemController {

    private final ItemService service;
    private final CollectionClient collections;

    public ItemController(ItemService service, CollectionClient collections) {
        this.service = service;
        this.collections = collections;
    }

    @GetMapping("/collections/{collectionId}/items")
    public PageResponse<ItemResponse> list(@AuthenticationPrincipal Jwt jwt,
                                           @PathVariable UUID collectionId,
                                           @RequestParam(required = false) String tag,
                                           @RequestParam(required = false) String q,
                                           @RequestParam(required = false) String sort,
                                           @RequestParam(defaultValue = "0") int page,
                                           @RequestParam(defaultValue = "20") int size) {
        return service.list(userId(jwt), collectionId, tag, q, sort, page, size);
    }

    @PostMapping("/collections/{collectionId}/items")
    public ResponseEntity<ItemResponse> create(@AuthenticationPrincipal Jwt jwt,
                                               @PathVariable UUID collectionId,
                                               @Valid @RequestBody ItemRequest request) {
        // Appel REST vers collection-service (timeout + retry + circuit breaker) : 404 si pas a lui, 503 si en panne
        collections.assertOwned(collectionId, jwt.getTokenValue());
        ItemResponse created = service.create(userId(jwt), collectionId, request);
        return ResponseEntity.created(URI.create("/api/v1/items/" + created.id())).body(created);
    }

    @GetMapping("/items/{id}")
    public ItemResponse get(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID id) {
        return service.get(userId(jwt), id);
    }

    @GetMapping("/items/counts")
    public List<CollectionItemCount> countByCollections(@AuthenticationPrincipal Jwt jwt,
                                                        @RequestParam List<UUID> collectionIds) {
        if (collectionIds.size() > 100) {
            throw new IllegalArgumentException("Au maximum 100 collections peuvent être comptées.");
        }
        return service.countByCollections(userId(jwt), collectionIds);
    }

    @DeleteMapping("/collections/{collectionId}/items")
    public ResponseEntity<Void> deleteCollectionItems(@AuthenticationPrincipal Jwt jwt,
                                                      @PathVariable UUID collectionId) {
        collections.assertOwned(collectionId, jwt.getTokenValue());
        service.deleteByCollection(userId(jwt), collectionId);
        return ResponseEntity.noContent().build();
    }

    @PatchMapping("/items/{id}")
    public ItemResponse update(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID id,
                               @Valid @RequestBody ItemUpdateRequest request) {
        return service.update(userId(jwt), id, request);
    }

    @PutMapping("/items/{id}")
    public ItemResponse replace(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID id,
                                @Valid @RequestBody ItemRequest request) {
        return service.replace(userId(jwt), id, request);
    }

    @DeleteMapping("/items/{id}")
    public ResponseEntity<Void> delete(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID id) {
        service.delete(userId(jwt), id);
        return ResponseEntity.noContent().build();
    }

    static UUID userId(Jwt jwt) {
        return UUID.fromString(jwt.getSubject());
    }
}
