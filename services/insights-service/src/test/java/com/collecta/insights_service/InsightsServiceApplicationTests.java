package com.collecta.insights_service;

import org.junit.jupiter.api.Disabled;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;

/**
 * Demarre tout le contexte Spring : necessite une base PostgreSQL.
 * Desactive pour les tests unitaires (mvn verify / CI) ; le demarrage reel
 * du service est verifie par les sondes Kubernetes et Prometheus (cible UP).
 */
@Disabled("Necessite PostgreSQL - couvert par le deploiement Kubernetes")
@SpringBootTest
class InsightsServiceApplicationTests {

    @Test
    void contextLoads() {
    }
}