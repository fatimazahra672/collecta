package com.collecta.gateway_service.filter;

import com.collecta.gateway_service.config.RateLimitProperties;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.mock.http.server.reactive.MockServerHttpRequest;
import org.springframework.mock.web.server.MockServerWebExchange;
import org.springframework.web.server.WebFilterChain;
import reactor.core.publisher.Mono;

import java.net.InetSocketAddress;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.concurrent.atomic.AtomicInteger;

import static org.assertj.core.api.Assertions.assertThat;

class RateLimitFilterTest {

    private RateLimitProperties properties;
    private MutableClock clock;
    private SimpleMeterRegistry registry;
    private RateLimitFilter filter;
    private AtomicInteger forwarded;
    private WebFilterChain chain;

    @BeforeEach
    void setUp() {
        properties = new RateLimitProperties();
        properties.setCapacity(3);
        properties.setWindow(Duration.ofSeconds(10));
        clock = new MutableClock(Instant.parse("2026-11-28T10:00:00Z"));
        registry = new SimpleMeterRegistry();
        filter = new RateLimitFilter(properties, clock, registry);
        forwarded = new AtomicInteger();
        chain = exchange -> {
            forwarded.incrementAndGet();
            return Mono.empty();
        };
    }

    private MockServerWebExchange call(String path, String ip) {
        MockServerWebExchange exchange = MockServerWebExchange.from(
                MockServerHttpRequest.get(path).remoteAddress(new InetSocketAddress(ip, 40000)).build());
        filter.filter(exchange, chain).block();
        return exchange;
    }

    @Test
    void laisse_passer_les_requetes_sous_la_limite() {
        for (int i = 0; i < 3; i++) {
            MockServerWebExchange exchange = call("/api/v1/collections", "10.0.0.1");
            assertThat(exchange.getResponse().getStatusCode()).isNotEqualTo(HttpStatus.TOO_MANY_REQUESTS);
        }
        assertThat(forwarded.get()).isEqualTo(3);
    }

    @Test
    void renvoie_429_au_dela_de_la_limite() {
        for (int i = 0; i < 3; i++) {
            call("/api/v1/collections", "10.0.0.1");
        }
        MockServerWebExchange exchange = call("/api/v1/collections", "10.0.0.1");

        assertThat(exchange.getResponse().getStatusCode()).isEqualTo(HttpStatus.TOO_MANY_REQUESTS);
        assertThat(exchange.getResponse().getHeaders().getFirst("Retry-After")).isEqualTo("10");
        assertThat(exchange.getResponse().getHeaders().getFirst("X-RateLimit-Remaining")).isEqualTo("0");
        assertThat(forwarded.get()).isEqualTo(3);
        assertThat(registry.get("collecta.gateway.ratelimit.rejected").counter().count()).isEqualTo(1.0);
    }

    @Test
    void la_limite_se_reinitialise_a_la_fenetre_suivante() {
        for (int i = 0; i < 4; i++) {
            call("/api/v1/collections", "10.0.0.1");
        }
        clock.advance(Duration.ofSeconds(10));

        MockServerWebExchange exchange = call("/api/v1/collections", "10.0.0.1");
        assertThat(exchange.getResponse().getStatusCode()).isNotEqualTo(HttpStatus.TOO_MANY_REQUESTS);
    }

    @Test
    void chaque_client_a_son_propre_compteur() {
        for (int i = 0; i < 4; i++) {
            call("/api/v1/collections", "10.0.0.1");
        }
        MockServerWebExchange exchange = call("/api/v1/collections", "10.0.0.2");
        assertThat(exchange.getResponse().getStatusCode()).isNotEqualTo(HttpStatus.TOO_MANY_REQUESTS);
    }

    @Test
    void actuator_n_est_jamais_limite() {
        for (int i = 0; i < 10; i++) {
            MockServerWebExchange exchange = call("/actuator/prometheus", "10.0.0.1");
            assertThat(exchange.getResponse().getStatusCode()).isNotEqualTo(HttpStatus.TOO_MANY_REQUESTS);
        }
        assertThat(forwarded.get()).isEqualTo(10);
    }

    @Test
    void filtre_desactive_ne_limite_rien() {
        properties.setEnabled(false);
        for (int i = 0; i < 10; i++) {
            call("/api/v1/collections", "10.0.0.1");
        }
        assertThat(forwarded.get()).isEqualTo(10);
    }

    /** Horloge que le test peut avancer. */
    private static final class MutableClock extends Clock {
        private Instant now;

        private MutableClock(Instant start) {
            this.now = start;
        }

        void advance(Duration duration) {
            now = now.plus(duration);
        }

        @Override
        public ZoneId getZone() {
            return ZoneOffset.UTC;
        }

        @Override
        public Clock withZone(ZoneId zone) {
            return this;
        }

        @Override
        public Instant instant() {
            return now;
        }
    }
}