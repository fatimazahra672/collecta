package com.collecta.gateway_service.config;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;

/**
 * Parametres du rate limiting de la gateway (prefixe collecta.rate-limit dans application.yml).
 * Par defaut : 20 requetes par fenetre de 10 secondes et par adresse IP.
 */
@Component
@ConfigurationProperties(prefix = "collecta.rate-limit")
public class RateLimitProperties {

    /** Active ou desactive le filtre. */
    private boolean enabled = true;

    /** Nombre maximal de requetes autorisees par fenetre. */
    private int capacity = 20;

    /** Duree d'une fenetre (ex. 10s, 1m). */
    private Duration window = Duration.ofSeconds(10);

    /**
     * Utiliser l'en-tete X-Forwarded-For pour identifier le client.
     * A n'activer que derriere un proxy de confiance (Ingress), sinon le client peut le falsifier.
     */
    private boolean trustForwardedFor = false;

    /** Chemins jamais limites (scrape Prometheus, sondes Kubernetes). */
    private List<String> excludedPaths = new ArrayList<>(List.of("/actuator/**"));

    public boolean isEnabled() { return enabled; }
    public void setEnabled(boolean enabled) { this.enabled = enabled; }

    public int getCapacity() { return capacity; }
    public void setCapacity(int capacity) { this.capacity = capacity; }

    public Duration getWindow() { return window; }
    public void setWindow(Duration window) { this.window = window; }

    public boolean isTrustForwardedFor() { return trustForwardedFor; }
    public void setTrustForwardedFor(boolean trustForwardedFor) { this.trustForwardedFor = trustForwardedFor; }

    public List<String> getExcludedPaths() { return excludedPaths; }
    public void setExcludedPaths(List<String> excludedPaths) { this.excludedPaths = excludedPaths; }
}