# Gateway Service

Point d'entrée unique de la plateforme **Collecta**. Ce service est responsable du routage des requêtes vers les autres microservices, de la validation des tokens JWT et de la limitation de débit (rate limiting).

## Stack technique

- **Java 21**
- **Spring Boot 3.3.5**
- **Spring Cloud Gateway** (WebFlux)
- **Spring Security** (pour la validation JWT future)
- **Spring Boot Actuator** (pour les métriques Prometheus)

## Architecture et rôle

La Gateway est le seul point d'exposition externe de l'application. Elle reçoit toutes les requêtes du frontend et les redirige vers le microservice approprié en interne. Elle ne possède pas de base de données.

Routes configurées actuellement :

| Chemin | Service cible | Port |
|---|---|------|
| `/api/v1/auth/**` | `auth-service` | 8080 |
| `/.well-known/jwks.json` | `auth-service` | 8080 |
| `/api/v1/stats/**` | `insights-service` | 8084 |
| `/api/v1/imports/**` | `insights-service` | 8084 |

## Configuration

La configuration des routes se trouve dans le fichier :

`src/main/resources/application.yml`

## Prérequis

- Java 21 installé
- Maven (ou utiliser le wrapper `mvnw` inclus)
- Les autres microservices (`auth-service`, `insights-service`) doivent être démarrés sur leurs ports respectifs pour que le routage fonctionne.

## Démarrage local

Pour lancer le service sur le port **8083** :

```bash
# Sous Windows (PowerShell ou CMD)
.\mvnw.cmd spring-boot:run

# Sous macOS / Linux
./mvnw spring-boot:run
```

## Tests et vérifications

Une fois le service démarré, vérifiez que les routes sont correctement chargées via l'endpoint Actuator :

```
GET http://localhost:8083/actuator/gateway/routes
```

## Observabilité

Le service expose les endpoints Actuator suivants pour la supervision :

- `/actuator/health` : état de santé de la Gateway.
- `/actuator/prometheus` : métriques pour Prometheus (configuré dans le dossier `monitoring/`).

## CI/CD

Ce service est testé et construit automatiquement par **GitHub Actions** lors des pull requests vers `main`.