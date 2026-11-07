package com.collecta.item.repository;

import com.collecta.item.entity.Item;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;
import java.util.UUID;

public interface ItemRepository extends JpaRepository<Item, UUID> {

    Optional<Item> findByIdAndOwnerId(UUID id, UUID ownerId);

    /** Utilise par la vue publique (pas de filtre sur le proprietaire). */
    Page<Item> findByCollectionId(UUID collectionId, Pageable pageable);
}
