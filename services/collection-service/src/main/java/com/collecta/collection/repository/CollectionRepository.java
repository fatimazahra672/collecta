package com.collecta.collection.repository;

import com.collecta.collection.entity.Collection;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;
import java.util.UUID;

public interface CollectionRepository extends JpaRepository<Collection, UUID> {

    Page<Collection> findByOwnerId(UUID ownerId, Pageable pageable);

    @Query("""
            select c from Collection c
            where c.ownerId = :ownerId
              and (lower(c.name) like lower(concat('%', :query, '%')) or
                   lower(coalesce(c.description, '')) like lower(concat('%', :query, '%')) or
                   lower(c.type) like lower(concat('%', :query, '%')))
            """)
    Page<Collection> searchByOwnerId(@Param("ownerId") UUID ownerId,
                                     @Param("query") String query,
                                     Pageable pageable);

    /** Controle de propriete : on ne retrouve une collection QUE si elle appartient a l'utilisateur. */
    Optional<Collection> findByIdAndOwnerId(UUID id, UUID ownerId);

    Optional<Collection> findByShareTokenAndPublicAccessTrue(String shareToken);

    /** Compte le nombre de collections appartenant à un utilisateur (pour les statistiques). */
    long countByOwnerId(UUID ownerId);
}