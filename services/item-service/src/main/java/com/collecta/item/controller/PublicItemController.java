package com.collecta.item.controller;

import com.collecta.item.client.CollectionClient;
import com.collecta.item.dto.PageResponse;
import com.collecta.item.dto.PublicItemResponse;
import com.collecta.item.service.ItemService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** Elements d'une collection partagee : accessible SANS JWT, uniquement avec un share_token valide. */
@RestController
@RequestMapping("/api/v1/public/collections")
public class PublicItemController {

    private final ItemService service;
    private final CollectionClient collections;

    public PublicItemController(ItemService service, CollectionClient collections) {
        this.service = service;
        this.collections = collections;
    }

    @GetMapping("/{shareToken}/items")
    public PageResponse<PublicItemResponse> items(@PathVariable String shareToken,
                                                  @RequestParam(defaultValue = "0") int page,
                                                  @RequestParam(defaultValue = "20") int size) {
        var collectionId = collections.resolvePublicCollection(shareToken);
        return service.listPublic(collectionId, page, size);
    }
}
