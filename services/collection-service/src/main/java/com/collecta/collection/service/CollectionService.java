package com.collecta.collection.service;

import com.collecta.collection.dto.CollectionRequest;
import com.collecta.collection.dto.CollectionResponse;
import com.collecta.collection.dto.CollectionUpdateRequest;
import com.collecta.collection.dto.PageResponse;
import com.collecta.collection.dto.PublicCollectionResponse;
import com.collecta.collection.dto.ShareResponse;
import com.collecta.collection.entity.Collection;
import com.collecta.collection.exception.NotFoundException;
import com.collecta.collection.repository.CollectionRepository;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.security.SecureRandom;
import java.util.Base64;
import java.util.UUID;

@Service
public class CollectionService {

    private static final SecureRandom RANDOM = new SecureRandom();
    private static final int TOKEN_BYTES = 32; // 256 bits (le cahier des charges exige >= 128 bits)

    private final CollectionRepository repository;

    public CollectionService(CollectionRepository repository) {
        this.repository = repository;
    }

    @Transactional(readOnly = true)
    public PageResponse<CollectionResponse> list(UUID ownerId, String query, int page, int size) {
        var pageable = PageRequest.of(Math.max(page, 0), Math.min(Math.max(size, 1), 100),
                Sort.by(Sort.Direction.DESC, "updatedAt"));
        String normalizedQuery = query == null ? "" : query.trim();
        return PageResponse.of(repository.searchByOwnerId(ownerId, normalizedQuery, pageable), CollectionResponse::from);
    }

    @Transactional
    public CollectionResponse create(UUID ownerId, CollectionRequest request) {
        Collection c = new Collection();
        c.setOwnerId(ownerId);
        c.setName(request.name().trim());
        c.setDescription(request.description());
        c.setType(request.type().trim().toUpperCase());
        c.setCoverMediaId(request.coverMediaId());
        return CollectionResponse.from(repository.save(c));
    }

    @Transactional(readOnly = true)
    public CollectionResponse get(UUID ownerId, UUID id) {
        return CollectionResponse.from(findOwned(ownerId, id));
    }

    @Transactional
    public CollectionResponse update(UUID ownerId, UUID id, CollectionUpdateRequest request) {
        Collection c = findOwned(ownerId, id);
        if (request.name() != null) c.setName(request.name().trim());
        if (request.description() != null) c.setDescription(request.description());
        if (request.type() != null) c.setType(request.type().trim().toUpperCase());
        if (request.coverItemId() != null) {
            c.setCoverItemId(request.coverItemId());
            c.setCoverMediaId(null);
        }
        if (request.coverMediaId() != null) {
            c.setCoverMediaId(request.coverMediaId());
            c.setCoverItemId(null);
        }
        return CollectionResponse.from(repository.save(c));
    }

    @Transactional
    public CollectionResponse replace(UUID ownerId, UUID id, CollectionRequest request) {
        Collection c = findOwned(ownerId, id);
        c.setName(request.name().trim());
        c.setDescription(request.description());
        c.setType(request.type().trim().toUpperCase());
        if (request.coverMediaId() != null) {
            c.setCoverMediaId(request.coverMediaId());
            c.setCoverItemId(null);
        }
        return CollectionResponse.from(repository.save(c));
    }

    @Transactional
    public void delete(UUID ownerId, UUID id) {
        repository.delete(findOwned(ownerId, id));
    }

    /** Active le partage. Rappeler cette methode regenere un token : l'ancien lien est revoque. */
    @Transactional
    public ShareResponse share(UUID ownerId, UUID id) {
        Collection c = findOwned(ownerId, id);
        c.setShareToken(generateToken());
        c.setPublicAccess(true);
        repository.save(c);
        return new ShareResponse(c.getShareToken(), "/public/collections/" + c.getShareToken());
    }

    /** Coupe le partage : le lien public ne fonctionne plus (404). */
    @Transactional
    public void revokeShare(UUID ownerId, UUID id) {
        Collection c = findOwned(ownerId, id);
        c.setShareToken(null);
        c.setPublicAccess(false);
        repository.save(c);
    }

    @Transactional(readOnly = true)
    public PublicCollectionResponse getPublic(String shareToken) {
        return repository.findByShareTokenAndPublicAccessTrue(shareToken)
                .map(PublicCollectionResponse::from)
                .orElseThrow(() -> new NotFoundException("Collection introuvable"));
    }

    // 404 (et non 403) si la collection n'est pas a l'utilisateur : on ne revele pas son existence.
    private Collection findOwned(UUID ownerId, UUID id) {
        return repository.findByIdAndOwnerId(id, ownerId)
                .orElseThrow(() -> new NotFoundException("Collection introuvable"));
    }

    static String generateToken() {
        byte[] bytes = new byte[TOKEN_BYTES];
        RANDOM.nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }

    /** Compte le nombre de collections appartenant à un utilisateur (pour les statistiques). */
    @Transactional(readOnly = true)
    public long count(UUID ownerId) {
        return repository.countByOwnerId(ownerId);
    }
}