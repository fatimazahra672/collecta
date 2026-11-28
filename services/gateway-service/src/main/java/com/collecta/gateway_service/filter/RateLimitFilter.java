package com.collecta.gateway_service.filter;

import com.collecta.gateway_service.config.RateLimitProperties;
import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.MeterRegistry;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.core.Ordered;
import org.springframework.core.io.buffer.DataBuffer;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.server.reactive.ServerHttpRequest;
import org.springframework.http.server.reactive.ServerHttpResponse;
import org.springframework.stereotype.Component;
import org.springframework.util.AntPathMatcher;
import org.springframework.web.server.ServerWebExchange;
import org.springframework.web.server.WebFilter;
import org.springframework.web.server.WebFilterChain;
import reactor.core.publisher.Mono;

import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Rate limiting de la gateway (scenario S-3) : au-dela de "capacity" requetes par fenetre
 * de temps et par client (adresse IP), la gateway repond 429 Too Many Requests.
 *
 * - Fenetre fixe en memoire : pas de Redis a deployer. La limite s'applique par replica
 *   de la gateway (avec 2 replicas, un client peut faire au plus 2 x capacity requetes).
 * - Le filtre passe AVANT Spring Security : les rafales sans token (attaque par force brute
 *   sur /api/v1/auth/login par exemple) sont aussi limitees.
 * - /actuator/** est exclu pour ne pas bloquer Prometheus ni les sondes Kubernetes.
 * - Chaque rejet incremente la metrique collecta_gateway_ratelimit_rejected_total.
 */
@Component
public class RateLimitFilter implements WebFilter, Ordered {

    /** Au-dela de ce nombre de clients suivis, les fenetres expirees sont purgees. */
    private static final int MAX_TRACKED_CLIENTS = 10_000;

    private final RateLimitProperties properties;
    private final Clock clock;
    private final Counter rejectedCounter;
    private final AntPathMatcher pathMatcher = new AntPathMatcher();
    private final Map<String, Window> windows = new ConcurrentHashMap<>();

    @Autowired
    public RateLimitFilter(RateLimitProperties properties, ObjectProvider<MeterRegistry> meterRegistry) {
        this(properties, Clock.systemUTC(), meterRegistry.getIfAvailable());
    }

    /** Constructeur utilise par les tests (horloge controlable, registre optionnel). */
    RateLimitFilter(RateLimitProperties properties, Clock clock, MeterRegistry meterRegistry) {
        this.properties = properties;
        this.clock = clock;
        this.rejectedCounter = meterRegistry == null ? null
                : Counter.builder("collecta.gateway.ratelimit.rejected")
                    .description("Requetes rejetees par le rate limiter de la gateway (HTTP 429)")
                    .register(meterRegistry);
    }

    @Override
    public Mono<Void> filter(ServerWebExchange exchange, WebFilterChain chain) {
        ServerHttpRequest request = exchange.getRequest();
        if (!properties.isEnabled() || isExcluded(request)) {
            return chain.filter(exchange);
        }

        long now = clock.millis();
        long windowMs = properties.getWindow().toMillis();
        int capacity = properties.getCapacity();

        Window window = windows.compute(clientKey(request),
                (key, current) -> (current == null || now - current.start >= windowMs) ? new Window(now) : current);
        int count = window.count.incrementAndGet();
        purgeIfNeeded(now, windowMs);

        ServerHttpResponse response = exchange.getResponse();
        response.getHeaders().set("X-RateLimit-Limit", String.valueOf(capacity));
        response.getHeaders().set("X-RateLimit-Remaining", String.valueOf(Math.max(0, capacity - count)));

        if (count <= capacity) {
            return chain.filter(exchange);
        }

        long retryAfterSeconds = Math.max(1, (window.start + windowMs - now + 999) / 1000);
        return reject(response, retryAfterSeconds);
    }

    /** Doit s'executer avant Spring Security (WebFilterChainProxy, ordre -100). */
    @Override
    public int getOrder() {
        return Ordered.HIGHEST_PRECEDENCE + 10;
    }

    private boolean isExcluded(ServerHttpRequest request) {
        if (HttpMethod.OPTIONS.equals(request.getMethod())) {
            return true; // requetes CORS preflight du navigateur
        }
        String path = request.getPath().pathWithinApplication().value();
        return properties.getExcludedPaths().stream().anyMatch(pattern -> pathMatcher.match(pattern, path));
    }

    private String clientKey(ServerHttpRequest request) {
        if (properties.isTrustForwardedFor()) {
            String forwardedFor = request.getHeaders().getFirst("X-Forwarded-For");
            if (forwardedFor != null && !forwardedFor.isBlank()) {
                return forwardedFor.split(",")[0].trim();
            }
        }
        InetSocketAddress remote = request.getRemoteAddress();
        if (remote == null) {
            return "unknown";
        }
        return remote.getAddress() != null ? remote.getAddress().getHostAddress() : remote.getHostString();
    }

    private void purgeIfNeeded(long now, long windowMs) {
        if (windows.size() > MAX_TRACKED_CLIENTS) {
            windows.entrySet().removeIf(entry -> now - entry.getValue().start >= windowMs);
        }
    }

    private Mono<Void> reject(ServerHttpResponse response, long retryAfterSeconds) {
        if (rejectedCounter != null) {
            rejectedCounter.increment();
        }
        response.setStatusCode(HttpStatus.TOO_MANY_REQUESTS);
        response.getHeaders().set("Retry-After", String.valueOf(retryAfterSeconds));
        response.getHeaders().setContentType(MediaType.APPLICATION_JSON);
        String body = "{\"status\":429,\"error\":\"Too Many Requests\","
                + "\"message\":\"Trop de requetes, reessayez dans " + retryAfterSeconds + " s\"}";
        DataBuffer buffer = response.bufferFactory().wrap(body.getBytes(StandardCharsets.UTF_8));
        return response.writeWith(Mono.just(buffer));
    }

    /** Fenetre de comptage d'un client. */
    private static final class Window {
        private final long start;
        private final AtomicInteger count = new AtomicInteger();

        private Window(long start) {
            this.start = start;
        }
    }
}