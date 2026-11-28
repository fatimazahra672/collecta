package com.collecta.insights_service.config;

import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableAsync;

/**
 * Active @Async : sans cette annotation, processImportAsync s'exécute
 * pendant la requête HTTP et bloque la réponse jusqu'à la fin de l'import.
 */
@Configuration
@EnableAsync
public class AsyncConfig {
}