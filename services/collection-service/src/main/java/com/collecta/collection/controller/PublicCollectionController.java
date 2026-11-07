package com.collecta.collection.controller;

import com.collecta.collection.dto.PublicCollectionResponse;
import com.collecta.collection.service.CollectionService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** Seul endpoint accessible SANS JWT. */
@RestController
@RequestMapping("/api/v1/public/collections")
public class PublicCollectionController {

    private final CollectionService service;

    public PublicCollectionController(CollectionService service) {
        this.service = service;
    }

    @GetMapping("/{shareToken}")
    public PublicCollectionResponse get(@PathVariable String shareToken) {
        return service.getPublic(shareToken);
    }
}
