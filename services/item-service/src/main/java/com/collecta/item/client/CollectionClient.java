package com.collecta.item.client;

import com.collecta.item.exception.NotFoundException;
import com.collecta.item.exception.ServiceUnavailableException;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import io.github.resilience4j.circuitbreaker.CallNotPermittedException;
import io.github.resilience4j.circuitbreaker.CircuitBreaker;
import io.github.resilience4j.retry.Retry;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatusCode;
import org.springframework.stereotype.Component;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.HttpServerErrorException;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestClient;

import java.util.UUID;
import java.util.function.Supplier;

/**
 * Appels REST vers collection-service, proteges par :
 *  - un TIMEOUT (configure dans la RestClient, voir ResilienceConfig),
 *  - un RETRY limite (1 nouvel essai) sur erreurs reseau / 5xx,
 *  - un CIRCUIT BREAKER : apres plusieurs echecs on n'appelle plus le service un moment et on repond 503 immediatement.
 * Le JWT de l'utilisateur est propage tel quel.
 */
@Component
public class CollectionClient {

    @JsonIgnoreProperties(ignoreUnknown = true)
    record CollectionRef(UUID id) {
    }

    private final RestClient restClient;
    private final CircuitBreaker circuitBreaker;
    private final Retry retry;

    public CollectionClient(RestClient collectionRestClient, CircuitBreaker collectionCircuitBreaker, Retry collectionRetry) {
        this.restClient = collectionRestClient;
        this.circuitBreaker = collectionCircuitBreaker;
        this.retry = collectionRetry;
    }

    /** Verifie que la collection appartient a l'utilisateur du JWT. Leve NotFoundException sinon. */
    public void assertOwned(UUID collectionId, String bearerToken) {
        call(() -> {
            try {
                restClient.get().uri("/api/v1/collections/{id}", collectionId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + bearerToken)
                        .retrieve().toBodilessEntity();
                return null;
            } catch (HttpClientErrorException e) {
                throw translate(e);
            }
        });
    }

    /** Vue publique : retrouve l'identifiant de collection a partir du share_token. */
    public UUID resolvePublicCollection(String shareToken) {
        CollectionRef ref = call(() -> {
            try {
                return restClient.get().uri("/api/v1/public/collections/{token}", shareToken)
                        .retrieve().body(CollectionRef.class);
            } catch (HttpClientErrorException e) {
                throw translate(e);
            }
        });
        if (ref == null || ref.id() == null) {
            throw new NotFoundException("Collection introuvable");
        }
        return ref.id();
    }

    private <T> T call(Supplier<T> supplier) {
        Supplier<T> decorated = Retry.decorateSupplier(retry, CircuitBreaker.decorateSupplier(circuitBreaker, supplier));
        try {
            return decorated.get();
        } catch (CallNotPermittedException e) {
            throw new ServiceUnavailableException("collection-service indisponible (circuit ouvert)", e);
        } catch (ResourceAccessException | HttpServerErrorException | UpstreamException e) {
            throw new ServiceUnavailableException("collection-service indisponible", e);
        }
    }

    /** 404/403 = "pas a toi / inexistante" ; tout autre 4xx est une erreur inattendue de l'appele. */
    private static RuntimeException translate(HttpClientErrorException e) {
        HttpStatusCode status = e.getStatusCode();
        if (status.value() == 404 || status.value() == 403) {
            return new NotFoundException("Collection introuvable");
        }
        return new UpstreamException(e);
    }

    static class UpstreamException extends RuntimeException {
        UpstreamException(Throwable cause) {
            super(cause);
        }
    }
}
