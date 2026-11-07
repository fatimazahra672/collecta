package com.collecta.collection.repository;

import com.collecta.collection.entity.Collection;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;
import java.util.UUID;

public interface CollectionRepository extends JpaRepository<Collection, UUID> {

    Page<Collection> findByOwnerId(UUID ownerId, Pageable pageable);

    /** Controle de propriete : on ne retrouve une collection QUE si elle appartient a l'utilisateur. */
    Optional<Collection> findByIdAndOwnerId(UUID id, UUID ownerId);

    Optional<Collection> findByShareTokenAndPublicAccessTrue(String shareToken);
}
