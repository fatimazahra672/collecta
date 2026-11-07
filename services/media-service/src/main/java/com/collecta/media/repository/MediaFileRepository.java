package com.collecta.media.repository;

import com.collecta.media.entity.MediaFile;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.Optional;
import java.util.UUID;

public interface MediaFileRepository extends JpaRepository<MediaFile, UUID> {
    Optional<MediaFile> findByIdAndOwnerId(UUID id, UUID ownerId);
}