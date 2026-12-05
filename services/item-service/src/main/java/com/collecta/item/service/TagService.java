package com.collecta.item.service;

import com.collecta.item.dto.TagResponse;
import com.collecta.item.entity.Tag;
import com.collecta.item.exception.ConflictException;
import com.collecta.item.exception.NotFoundException;
import com.collecta.item.repository.TagRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;

@Service
public class TagService {

    private final TagRepository tags;

    public TagService(TagRepository tags) {
        this.tags = tags;
    }

    @Transactional
    public List<TagResponse> list(UUID ownerId) {
        tags.deleteUnusedByOwnerId(ownerId);
        return tags.findByOwnerIdOrderByNameAsc(ownerId).stream()
                .map(t -> new TagResponse(t.getId(), t.getName())).toList();
    }

    @Transactional
    public TagResponse create(UUID ownerId, String name) {
        String normalized = normalize(name);
        if (tags.findByOwnerIdAndName(ownerId, normalized).isPresent()) {
            throw new ConflictException("Ce tag existe deja");
        }
        Tag saved = tags.save(new Tag(ownerId, normalized));
        return new TagResponse(saved.getId(), saved.getName());
    }

    @Transactional
    public void delete(UUID ownerId, UUID id) {
        Tag tag = tags.findByIdAndOwnerId(id, ownerId).orElseThrow(() -> new NotFoundException("Tag introuvable"));
        tags.delete(tag); // les lignes item_tags sont supprimees par ON DELETE CASCADE
    }

    @Transactional
    public void deleteUnused(UUID ownerId) {
        tags.deleteUnusedByOwnerId(ownerId);
    }

    /** Retrouve ou cree les tags demandes (par nom, sans distinction de casse). */
    @Transactional
    public Set<Tag> resolve(UUID ownerId, List<String> names) {
        Set<Tag> result = new HashSet<>();
        if (names == null) {
            return result;
        }
        for (String name : names) {
            String normalized = normalize(name);
            result.add(tags.findByOwnerIdAndName(ownerId, normalized)
                    .orElseGet(() -> tags.save(new Tag(ownerId, normalized))));
        }
        return result;
    }

    static String normalize(String name) {
        return name.trim().toLowerCase(Locale.ROOT);
    }
}
