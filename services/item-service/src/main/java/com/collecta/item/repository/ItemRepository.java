package com.collecta.item.repository;

import com.collecta.item.entity.Item;
import com.collecta.item.dto.CollectionItemCount;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface ItemRepository extends JpaRepository<Item, UUID> {

    Optional<Item> findByIdAndOwnerId(UUID id, UUID ownerId);

    /** Utilise par la vue publique (pas de filtre sur le proprietaire). */
    Page<Item> findByCollectionId(UUID collectionId, Pageable pageable);

    long deleteByOwnerIdAndCollectionId(UUID ownerId, UUID collectionId);

    @Query("""
            select new com.collecta.item.dto.CollectionItemCount(i.collectionId, count(i.id))
            from Item i
            where i.ownerId = :ownerId and i.collectionId in :collectionIds
            group by i.collectionId
            order by i.collectionId
            """)
    List<CollectionItemCount> countByOwnerAndCollectionIds(
            @Param("ownerId") UUID ownerId,
            @Param("collectionIds") List<UUID> collectionIds);
}
