package com.collecta.collection.service;

import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import static org.mockito.ArgumentMatchers.any;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import org.mockito.junit.jupiter.MockitoExtension;

import com.collecta.collection.dto.CollectionRequest;
import com.collecta.collection.dto.CollectionResponse;
import com.collecta.collection.dto.CollectionUpdateRequest;
import com.collecta.collection.entity.Collection;
import com.collecta.collection.exception.NotFoundException;
import com.collecta.collection.repository.CollectionRepository;

@ExtendWith(MockitoExtension.class)
class CollectionServiceTest {

    @Mock private CollectionRepository repository;
    @InjectMocks private CollectionService service;

    private final UUID owner = UUID.randomUUID();
    private final UUID id = UUID.randomUUID();

    private Collection owned() {
        Collection c = new Collection();
        c.setOwnerId(owner);
        c.setName("Livres de SF");
        c.setType("BOOK");
        return c;
    }

    @Test
    void create_setsOwnerFromJwt() {
        when(repository.save(any(Collection.class))).thenAnswer(i -> i.getArgument(0));

        UUID coverMediaId = UUID.randomUUID();
        CollectionResponse r = service.create(owner,
                new CollectionRequest("  Livres de SF ", "desc", "book", coverMediaId));

        assertEquals("Livres de SF", r.name());
        assertEquals("BOOK", r.type());
        assertEquals(coverMediaId, r.coverMediaId());
        assertFalse(r.isPublic());
    }

    @Test
    void get_otherUsersCollection_isNotFound() {
        UUID stranger = UUID.randomUUID();
        when(repository.findByIdAndOwnerId(id, stranger)).thenReturn(Optional.empty());

        assertThrows(NotFoundException.class, () -> service.get(stranger, id));
    }

    @Test
    void update_changesOnlyProvidedFields() {
        Collection c = owned();
        when(repository.findByIdAndOwnerId(id, owner)).thenReturn(Optional.of(c));
        when(repository.save(c)).thenReturn(c);

        CollectionResponse r = service.update(owner, id,
                new CollectionUpdateRequest("Nouveau nom", null, null, null, null));

        assertEquals("Nouveau nom", r.name());
        assertEquals("BOOK", r.type());
    }

    @Test
    void updateCoverMedia_clearsItemCover() {
        Collection c = owned();
        c.setCoverItemId(UUID.randomUUID());
        UUID coverMediaId = UUID.randomUUID();
        when(repository.findByIdAndOwnerId(id, owner)).thenReturn(Optional.of(c));
        when(repository.save(c)).thenReturn(c);

        CollectionResponse r = service.update(owner, id,
                new CollectionUpdateRequest(null, null, null, null, coverMediaId));

        assertEquals(coverMediaId, r.coverMediaId());
        assertNull(r.coverItemId());
    }

    @Test
    void updateCoverItem_clearsMediaCover() {
        Collection c = owned();
        c.setCoverMediaId(UUID.randomUUID());
        UUID coverItemId = UUID.randomUUID();
        when(repository.findByIdAndOwnerId(id, owner)).thenReturn(Optional.of(c));
        when(repository.save(c)).thenReturn(c);

        CollectionResponse r = service.update(owner, id,
                new CollectionUpdateRequest(null, null, null, coverItemId, null));

        assertEquals(coverItemId, r.coverItemId());
        assertNull(r.coverMediaId());
    }

    @Test
    void share_generatesLongRandomToken_andRegenerationRevokesOldOne() {
        Collection c = owned();
        when(repository.findByIdAndOwnerId(id, owner)).thenReturn(Optional.of(c));
        when(repository.save(c)).thenReturn(c);

        String first = service.share(owner, id).shareToken();
        String second = service.share(owner, id).shareToken();

        assertTrue(first.length() >= 43, ">= 256 bits en Base64 URL-safe");
        assertNotEquals(first, second);
        assertTrue(c.isPublicAccess());
    }

    @Test
    void revokeShare_clearsTokenAndVisibility() {
        Collection c = owned();
        c.setShareToken("abc");
        c.setPublicAccess(true);
        when(repository.findByIdAndOwnerId(id, owner)).thenReturn(Optional.of(c));

        service.revokeShare(owner, id);

        assertNull(c.getShareToken());
        assertFalse(c.isPublicAccess());
    }

    @Test
    void getPublic_unknownToken_isNotFound() {
        when(repository.findByShareTokenAndPublicAccessTrue("nope")).thenReturn(Optional.empty());

        assertThrows(NotFoundException.class, () -> service.getPublic("nope"));
    }

    @Test
    void delete_removesOwnedCollection() {
        Collection c = owned();
        when(repository.findByIdAndOwnerId(id, owner)).thenReturn(Optional.of(c));

        service.delete(owner, id);

        verify(repository).delete(c);
    }
}
