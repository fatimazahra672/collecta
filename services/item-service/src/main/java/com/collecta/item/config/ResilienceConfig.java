package com.collecta.item.config;

import com.collecta.item.exception.NotFoundException;
import io.github.resilience4j.circuitbreaker.CircuitBreaker;
import io.github.resilience4j.circuitbreaker.CircuitBreakerConfig;
import io.github.resilience4j.retry.Retry;
import io.github.resilience4j.retry.RetryConfig;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.web.client.HttpServerErrorException;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestClient;

import java.net.http.HttpClient;
import java.time.Duration;

@Configuration
public class ResilienceConfig {

    /** RestClient vers collection-service avec timeouts de connexion et de lecture. */
    @Bean
    public RestClient collectionRestClient(@Value("${collecta.collection-service.url}") String baseUrl,
                                           @Value("${collecta.collection-service.connect-timeout-ms}") long connectTimeoutMs,
                                           @Value("${collecta.collection-service.read-timeout-ms}") long readTimeoutMs) {
        HttpClient httpClient = HttpClient.newBuilder().version(HttpClient.Version.HTTP_1_1)
                .connectTimeout(Duration.ofMillis(connectTimeoutMs))
                .build();
        JdkClientHttpRequestFactory factory = new JdkClientHttpRequestFactory(httpClient);
        factory.setReadTimeout(Duration.ofMillis(readTimeoutMs));
        return RestClient.builder().baseUrl(baseUrl).requestFactory(factory).build();
    }

    /** Ouvre le circuit si >= 50 % d'echecs sur 10 appels ; reessaie apres 10 s. */
    @Bean
    public CircuitBreaker collectionCircuitBreaker() {
        return CircuitBreaker.of("collection-service", CircuitBreakerConfig.custom()
                .slidingWindowSize(10)
                .minimumNumberOfCalls(5)
                .failureRateThreshold(50)
                .waitDurationInOpenState(Duration.ofSeconds(10))
                .permittedNumberOfCallsInHalfOpenState(3)
                // "Collection introuvable" est une reponse normale, pas une panne
                .ignoreExceptions(NotFoundException.class)
                .build());
    }

    /** 1 seul nouvel essai, uniquement pour les erreurs reseau et 5xx. */
    @Bean
    public Retry collectionRetry() {
        return Retry.of("collection-service", RetryConfig.custom()
                .maxAttempts(2)
                .waitDuration(Duration.ofMillis(150))
                .retryExceptions(ResourceAccessException.class, HttpServerErrorException.class)
                .build());
    }
}
