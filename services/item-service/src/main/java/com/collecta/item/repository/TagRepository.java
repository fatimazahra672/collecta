package com.collecta.item.repository;

import com.collecta.item.entity.Tag;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface TagRepository extends JpaRepository<Tag, UUID> {

    List<Tag> findByOwnerIdOrderByNameAsc(UUID ownerId);

    Optional<Tag> findByOwnerIdAndName(UUID ownerId, String name);

    Optional<Tag> findByIdAndOwnerId(UUID id, UUID ownerId);
}
