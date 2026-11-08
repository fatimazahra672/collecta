package com.collecta.item.client;

import com.collecta.item.exception.NotFoundException;
import com.collecta.item.exception.ServiceUnavailableException;
import io.github.resilience4j.circuitbreaker.CircuitBreaker;
import io.github.resilience4j.circuitbreaker.CircuitBreakerConfig;
import io.github.resilience4j.retry.Retry;
import io.github.resilience4j.retry.RetryConfig;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;
import org.springframework.test.web.client.ExpectedCount;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.HttpServerErrorException;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestClient;

import java.time.Duration;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.header;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withResourceNotFound;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withServerError;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

/** Verifie le comportement de timeout/retry/circuit breaker sans reseau (serveur simule). */
class CollectionClientTest {

    private static final String BASE = "http://collection-service";

    private final UUID collectionId = UUID.randomUUID();
    private MockRestServiceServer server;
    private CollectionClient client;

    @BeforeEach
    void setUp() {
        RestClient.Builder builder = RestClient.builder().baseUrl(BASE);
        server = MockRestServiceServer.bindTo(builder).build();

        CircuitBreaker cb = CircuitBreaker.of("test", CircuitBreakerConfig.custom()
                .slidingWindowSize(2).minimumNumberOfCalls(2).failureRateThreshold(50)
                .waitDurationInOpenState(Duration.ofMinutes(1))
                .ignoreExceptions(NotFoundException.class).build());
        Retry retry = Retry.of("test", RetryConfig.custom().maxAttempts(2).waitDuration(Duration.ofMillis(1))
                .retryExceptions(ResourceAccessException.class, HttpServerErrorException.class).build());

        client = new CollectionClient(builder.build(), cb, retry);
    }

    @Test
    void assertOwned_forwardsJwt_andAcceptsOwnedCollection() {
        server.expect(requestTo(BASE + "/api/v1/collections/" + collectionId))
                .andExpect(method(HttpMethod.GET))
                .andExpect(header("Authorization", "Bearer tok"))
                .andRespond(withSuccess());

        assertDoesNotThrow(() -> client.assertOwned(collectionId, "tok"));
        server.verify();
    }

    @Test
    void assertOwned_404_meansNotOwned() {
        server.expect(requestTo(BASE + "/api/v1/collections/" + collectionId)).andRespond(withResourceNotFound());

        assertThrows(NotFoundException.class, () -> client.assertOwned(collectionId, "tok"));
        server.verify();
    }

    @Test
    void assertOwned_serverError_isRetriedOnce_thenBecomes503() {
        server.expect(ExpectedCount.times(2), requestTo(BASE + "/api/v1/collections/" + collectionId))
                .andRespond(withServerError());

        assertThrows(ServiceUnavailableException.class, () -> client.assertOwned(collectionId, "tok"));
        server.verify(); // exactement 2 appels : 1 essai + 1 retry
    }

    @Test
    void circuitOpens_afterRepeatedFailures_andStopsCallingTheService() {
        // 1er appel : 2 tentatives en echec -> le circuit s'ouvre
        server.expect(ExpectedCount.times(2), requestTo(BASE + "/api/v1/collections/" + collectionId))
                .andRespond(withServerError());
        assertThrows(ServiceUnavailableException.class, () -> client.assertOwned(collectionId, "tok"));

        // 2e appel : refuse immediatement, SANS requete HTTP (le serveur simule n'en attend plus)
        ServiceUnavailableException ex = assertThrows(ServiceUnavailableException.class,
                () -> client.assertOwned(collectionId, "tok"));
        assertEquals("collection-service indisponible (circuit ouvert)", ex.getMessage());
        server.verify();
    }

    @Test
    void resolvePublicCollection_returnsCollectionId() {
        server.expect(requestTo(BASE + "/api/v1/public/collections/abc"))
                .andRespond(withSuccess("{\"id\":\"" + collectionId + "\",\"name\":\"x\"}",
                        org.springframework.http.MediaType.APPLICATION_JSON));

        assertEquals(collectionId, client.resolvePublicCollection("abc"));
    }
}
