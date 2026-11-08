package com.collecta.item.service;

import com.collecta.item.entity.Tag;
import com.collecta.item.exception.ConflictException;
import com.collecta.item.exception.NotFoundException;
import com.collecta.item.repository.TagRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class TagServiceTest {

    @Mock private TagRepository repository;
    @InjectMocks private TagService service;

    private final UUID owner = UUID.randomUUID();

    @Test
    void create_normalizesName() {
        when(repository.findByOwnerIdAndName(owner, "cyberpunk")).thenReturn(Optional.empty());
        when(repository.save(any(Tag.class))).thenAnswer(i -> i.getArgument(0));

        assertEquals("cyberpunk", service.create(owner, "  CyberPunk ").name());
    }

    @Test
    void create_duplicate_isConflict() {
        when(repository.findByOwnerIdAndName(owner, "dune")).thenReturn(Optional.of(new Tag(owner, "dune")));

        assertThrows(ConflictException.class, () -> service.create(owner, "Dune"));
    }

    @Test
    void resolve_reusesExistingAndCreatesMissing() {
        Tag existing = new Tag(owner, "classique");
        when(repository.findByOwnerIdAndName(owner, "classique")).thenReturn(Optional.of(existing));
        when(repository.findByOwnerIdAndName(owner, "nouveau")).thenReturn(Optional.empty());
        when(repository.save(any(Tag.class))).thenAnswer(i -> i.getArgument(0));

        Set<Tag> tags = service.resolve(owner, List.of("Classique", "nouveau"));

        assertEquals(2, tags.size());
        assertEquals(true, tags.contains(existing));
    }

    @Test
    void delete_unknownTag_isNotFound() {
        UUID id = UUID.randomUUID();
        when(repository.findByIdAndOwnerId(id, owner)).thenReturn(Optional.empty());

        assertThrows(NotFoundException.class, () -> service.delete(owner, id));
    }
}
