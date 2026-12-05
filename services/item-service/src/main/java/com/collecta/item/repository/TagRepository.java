package com.collecta.item.repository;

import com.collecta.item.entity.Tag;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface TagRepository extends JpaRepository<Tag, UUID> {

    List<Tag> findByOwnerIdOrderByNameAsc(UUID ownerId);

    Optional<Tag> findByOwnerIdAndName(UUID ownerId, String name);

    Optional<Tag> findByIdAndOwnerId(UUID id, UUID ownerId);

    @Modifying
    @Query(value = """
            delete from tags t
            where t.owner_id = :ownerId
              and not exists (
                  select 1
                  from item_tags it
                  join items i on i.id = it.item_id
                  where it.tag_id = t.id
                    and i.owner_id = :ownerId
              )
            """, nativeQuery = true)
    int deleteUnusedByOwnerId(@Param("ownerId") UUID ownerId);
}
