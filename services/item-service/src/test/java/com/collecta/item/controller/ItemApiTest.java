package com.collecta.item.controller;

import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import org.mockito.Mockito;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import org.springframework.test.web.servlet.request.RequestPostProcessor;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;

import com.collecta.item.client.CollectionClient;
import com.collecta.item.exception.NotFoundException;
import com.collecta.item.exception.ServiceUnavailableException;

/** Integration : vraie PostgreSQL (extension pg_trgm, JSONB, tsvector) ; collection-service est simule. Necessite Docker. */
@SpringBootTest
@Testcontainers(disabledWithoutDocker = true)
class ItemApiTest {

    @Container
    static final PostgreSQLContainer POSTGRES = new PostgreSQLContainer("postgres:16-alpine");

    @DynamicPropertySource
    static void props(DynamicPropertyRegistry r) {
        r.add("spring.datasource.url", POSTGRES::getJdbcUrl);
        r.add("spring.datasource.username", POSTGRES::getUsername);
        r.add("spring.datasource.password", POSTGRES::getPassword);
    }

    @MockitoBean private CollectionClient collectionClient;
    @Autowired private WebApplicationContext context;
    private MockMvc mvc;

    private final UUID aya = UUID.randomUUID();
    private final UUID sara = UUID.randomUUID();

    @BeforeEach
    void setUp() {
        Mockito.reset(collectionClient);
        mvc = MockMvcBuilders.webAppContextSetup(context).apply(springSecurity()).build();
    }

    private RequestPostProcessor as(UUID user) {
        return jwt().jwt(j -> j.subject(user.toString()));
    }

    private void addItem(UUID user, UUID collection, String json) throws Exception {
        mvc.perform(post("/api/v1/collections/" + collection + "/items").with(as(user))
                        .contentType(MediaType.APPLICATION_JSON).content(json))
                .andExpect(status().isCreated());
    }

    @Test
    void withoutJwt_isUnauthorized() throws Exception {
        mvc.perform(get("/api/v1/collections/" + UUID.randomUUID() + "/items")).andExpect(status().isUnauthorized());
    }

    @Test
    void createItem_storesJsonbMetadata_andTags() throws Exception {
        UUID col = UUID.randomUUID();
        mvc.perform(post("/api/v1/collections/" + col + "/items").with(as(aya))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\":\"Dune\",\"creator\":\"Frank Herbert\",\"rating\":5,"
                                + "\"metadata\":{\"isbn\":\"978-2-266-32041-5\",\"pages\":896},"
                                + "\"tags\":[\"Classique\",\"space-opera\"]}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.metadata.isbn").value("978-2-266-32041-5"))
                .andExpect(jsonPath("$.metadata.pages").value(896))
                .andExpect(jsonPath("$.tags[0]").value("classique"))
                .andExpect(jsonPath("$.tags[1]").value("space-opera"));
    }

    @Test
    void search_toleratesTypos_andFiltersByTag() throws Exception {
        UUID col = UUID.randomUUID();
        addItem(aya, col, "{\"title\":\"Neuromancien\",\"creator\":\"William Gibson\",\"tags\":[\"cyberpunk\"]}");
        addItem(aya, col, "{\"title\":\"Dune\",\"creator\":\"Frank Herbert\",\"tags\":[\"classique\"]}");

        // Faute de frappe : "Nueromancien" doit trouver "Neuromancien" (pg_trgm)
        mvc.perform(get("/api/v1/collections/" + col + "/items").with(as(aya)).param("q", "Nueromancien"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(1))
                .andExpect(jsonPath("$.content[0].title").value("Neuromancien"));

        // Full-text sur un mot du createur
        mvc.perform(get("/api/v1/collections/" + col + "/items").with(as(aya)).param("q", "herbert"))
                .andExpect(jsonPath("$.content[0].title").value("Dune"));

        // Filtre par tag
        mvc.perform(get("/api/v1/collections/" + col + "/items").with(as(aya)).param("tag", "cyberpunk"))
                .andExpect(jsonPath("$.totalElements").value(1))
                .andExpect(jsonPath("$.content[0].title").value("Neuromancien"));

        // Recherche texte dans les tags
        mvc.perform(get("/api/v1/collections/" + col + "/items").with(as(aya)).param("q", "cyberpunk"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(1))
                .andExpect(jsonPath("$.content[0].title").value("Neuromancien"));

        // Tri par titre
        mvc.perform(get("/api/v1/collections/" + col + "/items").with(as(aya)).param("sort", "title"))
                .andExpect(jsonPath("$.content[0].title").value("Dune"));
    }

    @Test
    void items_areIsolatedPerOwner() throws Exception {
        UUID col = UUID.randomUUID();
        addItem(aya, col, "{\"title\":\"Secret d'Aya\"}");

        mvc.perform(get("/api/v1/collections/" + col + "/items").with(as(sara)))
                .andExpect(jsonPath("$.totalElements").value(0));
    }

    @Test
    void collectionCounts_areScopedToOwnerAndRequestedCollections() throws Exception {
        UUID collection = UUID.fromString("00000000-0000-0000-0000-000000000001");
        UUID otherCollection = UUID.fromString("00000000-0000-0000-0000-000000000002");
        addItem(aya, collection, "{\"title\":\"Dune\"}");
        addItem(aya, collection, "{\"title\":\"Neuromancien\"}");
        addItem(aya, otherCollection, "{\"title\":\"Fondation\"}");

        mvc.perform(get("/api/v1/items/counts").with(as(aya))
                        .param("collectionIds", collection + "," + otherCollection))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2))
                .andExpect(jsonPath("$[0].collectionId").value(collection.toString()))
                .andExpect(jsonPath("$[0].itemCount").value(2))
                .andExpect(jsonPath("$[1].collectionId").value(otherCollection.toString()))
                .andExpect(jsonPath("$[1].itemCount").value(1));

        mvc.perform(get("/api/v1/items/counts").with(as(sara)).param("collectionIds", collection.toString()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$").isEmpty());
    }

    @Test
    void deletingCollectionItems_removesOnlyTheOwnersItems() throws Exception {
        UUID collection = UUID.randomUUID();
        addItem(aya, collection, "{\"title\":\"Dune\"}");

        mvc.perform(delete("/api/v1/collections/" + collection + "/items").with(as(aya)))
                .andExpect(status().isNoContent());
        mvc.perform(get("/api/v1/collections/" + collection + "/items").with(as(aya)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(0));
    }

    @Test
    void updateAndDeleteItem_ownerOnly() throws Exception {
        UUID col = UUID.randomUUID();
        addItem(aya, col, "{\"title\":\"Dune\"}");
        String id = com.jayway.jsonpath.JsonPath.read(
                mvc.perform(get("/api/v1/collections/" + col + "/items").with(as(aya)))
                        .andReturn().getResponse().getContentAsString(), "$.content[0].id");

        mvc.perform(patch("/api/v1/items/" + id).with(as(aya)).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"rating\":4,\"tags\":[\"top\"]}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.rating").value(4))
                .andExpect(jsonPath("$.title").value("Dune")).andExpect(jsonPath("$.tags[0]").value("top"));

        mvc.perform(delete("/api/v1/items/" + id).with(as(sara))).andExpect(status().isNotFound());
        mvc.perform(delete("/api/v1/items/" + id).with(as(aya))).andExpect(status().isNoContent());
        mvc.perform(get("/api/v1/items/" + id).with(as(aya))).andExpect(status().isNotFound());
    }

    @Test
    void createItem_inSomeoneElsesCollection_is404() throws Exception {
        UUID col = UUID.randomUUID();
        Mockito.doThrow(new NotFoundException("Collection introuvable"))
                .when(collectionClient).assertOwned(eq(col), any());

        mvc.perform(post("/api/v1/collections/" + col + "/items").with(as(sara))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"title\":\"Intrus\"}"))
                .andExpect(status().isNotFound());
    }

    @Test
    void createItem_whenCollectionServiceDown_is503_butReadsStillWork() throws Exception {
        UUID col = UUID.randomUUID();
        Mockito.doThrow(new ServiceUnavailableException("collection-service indisponible", null))
                .when(collectionClient).assertOwned(eq(col), any());

        mvc.perform(post("/api/v1/collections/" + col + "/items").with(as(aya))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"title\":\"X\"}"))
                .andExpect(status().isServiceUnavailable());

        // Les lectures n'appellent pas collection-service : elles continuent de fonctionner
        mvc.perform(get("/api/v1/collections/" + col + "/items").with(as(aya))).andExpect(status().isOk());
    }

    @Test
    void tagUsage_countsOnlyTagsCurrentlyUsedByOwnedItems() throws Exception {
        UUID collection = UUID.randomUUID();
        addItem(aya, collection, "{\"title\":\"Dune\",\"tags\":[\"classique\",\"space-opera\"]}");
        addItem(aya, collection, "{\"title\":\"Fondation\",\"tags\":[\"classique\"]}");
        addItem(sara, collection, "{\"title\":\"Neuromancien\",\"tags\":[\"cyberpunk\"]}");

        mvc.perform(get("/api/v1/items/stats/by-tag").with(as(aya)))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.length()").value(2))
        .andExpect(jsonPath("$[0].name").value("classique"))
        .andExpect(jsonPath("$[0].itemCount").value(2))
        .andExpect(jsonPath("$[1].name").value("space-opera"))
        .andExpect(jsonPath("$[1].itemCount").value(1));
    }

    @Test
    void unusedTags_areRemovedWhenItemTagsOrItemsAreRemoved() throws Exception {
        UUID owner = UUID.randomUUID();
        UUID collection = UUID.randomUUID();
        addItem(owner, collection, "{\"title\":\"Dune\",\"tags\":[\"abandoned\",\"shared\"]}");
        addItem(owner, collection, "{\"title\":\"Fondation\",\"tags\":[\"shared\"]}");

        String duneId = com.jayway.jsonpath.JsonPath.read(
        mvc.perform(get("/api/v1/collections/" + collection + "/items").with(as(owner)).param("q", "Dune"))
                .andReturn().getResponse().getContentAsString(),
        "$.content[0].id");
        mvc.perform(patch("/api/v1/items/" + duneId).with(as(owner))
                .contentType(MediaType.APPLICATION_JSON).content("{\"tags\":[]}"))
        .andExpect(status().isOk());

        mvc.perform(get("/api/v1/tags").with(as(owner)))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.length()").value(1))
        .andExpect(jsonPath("$[0].name").value("shared"));

        String fondationId = com.jayway.jsonpath.JsonPath.read(
        mvc.perform(get("/api/v1/collections/" + collection + "/items").with(as(owner)).param("q", "Fondation"))
                .andReturn().getResponse().getContentAsString(),
        "$.content[0].id");
        mvc.perform(delete("/api/v1/items/" + fondationId).with(as(owner))).andExpect(status().isNoContent());
        mvc.perform(get("/api/v1/tags").with(as(owner)))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$").isEmpty());

        UUID otherCollection = UUID.randomUUID();
        addItem(owner, otherCollection, "{\"title\":\"Collection item\",\"tags\":[\"collection-only\"]}");
        mvc.perform(delete("/api/v1/collections/" + otherCollection + "/items").with(as(owner)))
        .andExpect(status().isNoContent());
        mvc.perform(get("/api/v1/tags").with(as(owner)))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$").isEmpty());
    }

    @Test
    void tags_createDuplicateIs409_andUnusedTagsAreRemovedOnList() throws Exception {
        UUID owner = UUID.randomUUID();
        mvc.perform(post("/api/v1/tags").with(as(owner)).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"Favori\"}"))
                .andExpect(status().isCreated()).andExpect(jsonPath("$.name").value("favori"));
        mvc.perform(post("/api/v1/tags").with(as(owner)).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"favori\"}"))
                .andExpect(status().isConflict());
        mvc.perform(get("/api/v1/tags").with(as(owner)))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$").isEmpty());
        mvc.perform(get("/api/v1/tags").with(as(sara))).andExpect(jsonPath("$").isEmpty());
    }
}
