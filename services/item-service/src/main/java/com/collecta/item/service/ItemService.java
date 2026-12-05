package com.collecta.item.service;

import com.collecta.item.dto.ItemRequest;
import com.collecta.item.dto.ItemResponse;
import com.collecta.item.dto.ItemUpdateRequest;
import com.collecta.item.dto.PageResponse;
import com.collecta.item.dto.PublicItemResponse;
import com.collecta.item.dto.CollectionItemCount;
import com.collecta.item.dto.TagUsage;
import com.collecta.item.entity.Item;
import com.collecta.item.exception.NotFoundException;
import com.collecta.item.repository.ItemRepository;
import com.collecta.item.repository.ItemSearchRepository;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@Service
public class ItemService {

    private final ItemRepository items;
    private final ItemSearchRepository search;
    private final TagService tags;
    private final ItemMapper mapper;

    public ItemService(ItemRepository items, ItemSearchRepository search, TagService tags, ItemMapper mapper) {
        this.items = items;
        this.search = search;
        this.tags = tags;
        this.mapper = mapper;
    }

    @Transactional
    public ItemResponse create(UUID ownerId, UUID collectionId, ItemRequest r) {
        Item item = new Item();
        item.setOwnerId(ownerId);
        item.setCollectionId(collectionId);
        item.setTitle(r.title().trim());
        item.setSubtitle(r.subtitle());
        item.setCreator(r.creator());
        item.setCoverMediaId(r.coverMediaId());
        item.setRating(r.rating());
        item.setStatus(r.status());
        item.setNotes(r.notes());
        item.setMetadata(mapper.metadataToJson(r.metadata()));
        item.setTags(tags.resolve(ownerId, r.tags()));
        return mapper.toResponse(items.save(item));
    }

    @Transactional(readOnly = true)
    public PageResponse<ItemResponse> list(UUID ownerId, UUID collectionId, String tag, String q, String sort,
                                           int page, int size) {
        int p = Math.max(page, 0);
        int s = Math.min(Math.max(size, 1), 100);
        var result = search.search(ownerId, collectionId, tag, q, sort, p, s);
        int totalPages = (int) Math.ceil(result.total() / (double) s);
        return new PageResponse<>(result.items().stream().map(mapper::toResponse).toList(), p, s, result.total(), totalPages);
    }

    @Transactional(readOnly = true)
    public ItemResponse get(UUID ownerId, UUID id) {
        return mapper.toResponse(findOwned(ownerId, id));
    }

    @Transactional(readOnly = true)
    public List<CollectionItemCount> countByCollections(UUID ownerId, List<UUID> collectionIds) {
        return collectionIds.isEmpty()
                ? List.of()
                : items.countByOwnerAndCollectionIds(ownerId, collectionIds);
    }

    @Transactional
    public long deleteByCollection(UUID ownerId, UUID collectionId) {
        long deletedItems = items.deleteByOwnerIdAndCollectionId(ownerId, collectionId);
        items.flush();
        tags.deleteUnused(ownerId);
        return deletedItems;
    }

    @Transactional
    public ItemResponse update(UUID ownerId, UUID id, ItemUpdateRequest r) {
        Item item = findOwned(ownerId, id);
        if (r.title() != null) item.setTitle(r.title().trim());
        if (r.subtitle() != null) item.setSubtitle(r.subtitle());
        if (r.creator() != null) item.setCreator(r.creator());
        if (r.coverMediaId() != null) item.setCoverMediaId(r.coverMediaId());
        if (r.rating() != null) item.setRating(r.rating());
        if (r.status() != null) item.setStatus(r.status());
        if (r.notes() != null) item.setNotes(r.notes());
        if (r.metadata() != null) item.setMetadata(mapper.metadataToJson(r.metadata()));
        if (r.tags() != null) item.setTags(tags.resolve(ownerId, r.tags()));
        ItemResponse response = mapper.toResponse(items.save(item));
        if (r.tags() != null) {
            items.flush();
            tags.deleteUnused(ownerId);
        }
        return response;
    }

    @Transactional
    public ItemResponse replace(UUID ownerId, UUID id, ItemRequest r) {
        Item item = findOwned(ownerId, id);
        item.setTitle(r.title().trim());
        item.setSubtitle(r.subtitle());
        item.setCreator(r.creator());
        item.setCoverMediaId(r.coverMediaId());
        item.setRating(r.rating());
        item.setStatus(r.status());
        item.setNotes(r.notes());
        item.setMetadata(mapper.metadataToJson(r.metadata()));
        item.setTags(tags.resolve(ownerId, r.tags()));
        ItemResponse response = mapper.toResponse(items.save(item));
        items.flush();
        tags.deleteUnused(ownerId);
        return response;
    }

    @Transactional
    public void delete(UUID ownerId, UUID id) {
        items.delete(findOwned(ownerId, id));
        items.flush();
        tags.deleteUnused(ownerId);
    }

    @Transactional(readOnly = true)
    public PageResponse<PublicItemResponse> listPublic(UUID collectionId, int page, int size) {
        var pageable = PageRequest.of(Math.max(page, 0), Math.min(Math.max(size, 1), 100), Sort.by("title"));
        return PageResponse.of(items.findByCollectionId(collectionId, pageable), mapper::toPublicResponse);
    }

    private Item findOwned(UUID ownerId, UUID id) {
        return items.findByIdAndOwnerId(id, ownerId).orElseThrow(() -> new NotFoundException("Element introuvable"));
    }

    // --- MÉTHODES POUR LES STATISTIQUES ---

    @Transactional(readOnly = true)
    public long count(UUID ownerId) {
        return items.countByOwnerId(ownerId);
    }

    @Transactional(readOnly = true)
    public double averageRating(UUID ownerId) {
        return items.averageRatingByOwnerId(ownerId);
    }

    @Transactional(readOnly = true)
    public long last30DaysCount(UUID ownerId) {
        // createdAt est un Instant dans l'entité Item : on compare avec un Instant
        return items.countByOwnerIdAndCreatedAtAfter(ownerId, Instant.now().minus(30, ChronoUnit.DAYS));
    }

    // --- SUPPRIMÉ : countByType (le champ 'type' n'existe pas dans Item) ---

    @Transactional(readOnly = true)
    public Map<Integer, Long> countByRating(UUID ownerId) {
        Map<Integer, Long> result = new HashMap<>();
        for (Object[] row : items.countByRating(ownerId)) {
            result.put((Integer) row[0], (Long) row[1]);
        }
        return result;
    }

    @Transactional(readOnly = true)
    public Map<String, Long> countByMonth(UUID ownerId) {
        Map<String, Long> result = new HashMap<>();
        for (Object[] row : items.countByMonth(ownerId)) {
            result.put(row[0].toString(), (Long) row[1]);
        }
        return result;
    }

    @Transactional(readOnly = true)
    public List<TagUsage> countByTag(UUID ownerId) {
        return items.countByTagForOwner(ownerId);
    }
}