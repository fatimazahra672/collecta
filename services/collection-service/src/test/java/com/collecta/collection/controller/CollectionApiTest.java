package com.collecta.collection.controller;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.request.RequestPostProcessor;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;

import java.util.UUID;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Test d'integration : vraie base PostgreSQL (Testcontainers) + migrations Flyway. Necessite Docker. */
@SpringBootTest
@Testcontainers(disabledWithoutDocker = true)
class CollectionApiTest {

    @Container
    static final PostgreSQLContainer POSTGRES = new PostgreSQLContainer("postgres:16-alpine");

    @DynamicPropertySource
    static void props(DynamicPropertyRegistry r) {
        r.add("spring.datasource.url", POSTGRES::getJdbcUrl);
        r.add("spring.datasource.username", POSTGRES::getUsername);
        r.add("spring.datasource.password", POSTGRES::getPassword);
    }

    @Autowired private WebApplicationContext context;
    private MockMvc mvc;

    private final UUID aya = UUID.randomUUID();
    private final UUID sara = UUID.randomUUID();

    @BeforeEach
    void setUp() {
        mvc = MockMvcBuilders.webAppContextSetup(context).apply(springSecurity()).build();
    }

    private RequestPostProcessor as(UUID user) {
        return jwt().jwt(j -> j.subject(user.toString()));
    }

    private String createCollection(UUID user) throws Exception {
        MvcResult res = mvc.perform(post("/api/v1/collections").with(as(user))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"Livres de SF\",\"description\":\"Cyberpunk\",\"type\":\"book\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.type").value("BOOK"))
                .andReturn();
        Matcher m = Pattern.compile("\"id\":\"([0-9a-f-]{36})\"").matcher(res.getResponse().getContentAsString());
        m.find();
        return m.group(1);
    }

    @Test
    void withoutJwt_isUnauthorized() throws Exception {
        mvc.perform(get("/api/v1/collections")).andExpect(status().isUnauthorized());
    }

    @Test
    void invalidBody_isBadRequest() throws Exception {
        mvc.perform(post("/api/v1/collections").with(as(aya))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"name\":\"\",\"type\":\"book\"}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void createWithUploadedCover_returnsCoverMediaIdInPrivateAndPublicViews() throws Exception {
        UUID coverMediaId = UUID.randomUUID();
        MvcResult result = mvc.perform(post("/api/v1/collections").with(as(aya))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"Avec couverture\",\"type\":\"book\",\"coverMediaId\":\""
                                + coverMediaId + "\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.coverMediaId").value(coverMediaId.toString()))
                .andReturn();
        Matcher idMatcher = Pattern.compile("\"id\":\"([0-9a-f-]{36})\"")
                .matcher(result.getResponse().getContentAsString());
        idMatcher.find();
        String collectionId = idMatcher.group(1);

        MvcResult shareResult = mvc.perform(post("/api/v1/collections/" + collectionId + "/share").with(as(aya)))
                .andExpect(status().isOk()).andReturn();
        Matcher tokenMatcher = Pattern.compile("\"shareToken\":\"([^\"]+)\"")
                .matcher(shareResult.getResponse().getContentAsString());
        tokenMatcher.find();

        mvc.perform(get("/api/v1/public/collections/" + tokenMatcher.group(1)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.coverMediaId").value(coverMediaId.toString()));
    }

    @Test
    void ownerSeesOwnCollection_butOtherUserGets404() throws Exception {
        String id = createCollection(aya);

        mvc.perform(get("/api/v1/collections/" + id).with(as(aya))).andExpect(status().isOk());
        mvc.perform(get("/api/v1/collections/" + id).with(as(sara))).andExpect(status().isNotFound());
        mvc.perform(delete("/api/v1/collections/" + id).with(as(sara))).andExpect(status().isNotFound());
        mvc.perform(get("/api/v1/collections").with(as(sara)))
                .andExpect(status().isOk()).andExpect(jsonPath("$.totalElements").value(0));
    }

    @Test
    void search_filtersOwnedCollectionsByNameDescriptionAndType() throws Exception {
        createCollection(aya);
        mvc.perform(get("/api/v1/collections").with(as(aya)).param("q", "cyberpunk"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(1))
                .andExpect(jsonPath("$.content[0].name").value("Livres de SF"));
        mvc.perform(get("/api/v1/collections").with(as(sara)).param("q", "Livres"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(0));
    }

    @Test
    void shareThenRevoke_controlsPublicAccess() throws Exception {
        String id = createCollection(aya);

        MvcResult res = mvc.perform(post("/api/v1/collections/" + id + "/share").with(as(aya)))
                .andExpect(status().isOk()).andReturn();
        Matcher m = Pattern.compile("\"shareToken\":\"([^\"]+)\"").matcher(res.getResponse().getContentAsString());
        m.find();
        String token = m.group(1);

        // Public : sans JWT, sans donnee privee
        mvc.perform(get("/api/v1/public/collections/" + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Livres de SF"))
                .andExpect(jsonPath("$.ownerId").doesNotExist())
                .andExpect(jsonPath("$.shareToken").doesNotExist());

        // Revocation : le lien ne marche plus
        mvc.perform(delete("/api/v1/collections/" + id + "/share").with(as(aya))).andExpect(status().isNoContent());
        mvc.perform(get("/api/v1/public/collections/" + token)).andExpect(status().isNotFound());
    }
}
