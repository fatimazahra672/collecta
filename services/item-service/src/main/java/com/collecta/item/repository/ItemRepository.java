package com.collecta.item.repository;

import com.collecta.item.entity.Item;
import com.collecta.item.dto.CollectionItemCount;
import com.collecta.item.dto.TagUsage;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface ItemRepository extends JpaRepository<Item, UUID> {

    Optional<Item> findByIdAndOwnerId(UUID id, UUID ownerId);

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


    long countByOwnerId(UUID ownerId);

    @Query("select coalesce(avg(i.rating), 0) from Item i where i.ownerId = :ownerId and i.rating is not null")
    double averageRatingByOwnerId(@Param("ownerId") UUID ownerId);

    // createdAt est un Instant dans l'entité Item : le paramètre doit être un Instant
    @Query("select count(i) from Item i where i.ownerId = :ownerId and i.createdAt >= :since")
    long countByOwnerIdAndCreatedAtAfter(@Param("ownerId") UUID ownerId, @Param("since") Instant since);


    @Query("select i.rating, count(i) from Item i where i.ownerId = :ownerId and i.rating is not null group by i.rating")
    List<Object[]> countByRating(@Param("ownerId") UUID ownerId);

    @Query("select function('date_trunc', 'month', i.createdAt), count(i) from Item i where i.ownerId = :ownerId group by function('date_trunc', 'month', i.createdAt) order by 1")
    List<Object[]> countByMonth(@Param("ownerId") UUID ownerId);

    @Query("""
            select new com.collecta.item.dto.TagUsage(t.name, count(i.id))
            from Item i join i.tags t
            where i.ownerId = :ownerId
            group by t.name
            order by count(i.id) desc, t.name asc
            """)
    List<TagUsage> countByTagForOwner(@Param("ownerId") UUID ownerId);
}