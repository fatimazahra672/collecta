# Insights Service

Microservice responsable des statistiques et de l'import de données CSV pour la plateforme **Collecta**. Il permet de suivre l'évolution des collections et d'importer des données depuis des sources externes (comme Goodreads ou Letterboxd).

## Stack technique

- **Java 21**
- **Spring Boot 3.3.5**
- **Spring Data JPA** (Hibernate)
- **PostgreSQL 16** (base de données `insights_db`)
- **Traitement asynchrone** (`@Async` de Spring)
- **Spring Boot Actuator** (pour les métriques Prometheus)

## Rôle et fonctionnalités

Ce service gère deux domaines principaux :

1. **Les statistiques** : agrégation des données (nombre d'éléments, répartition par type, etc.) pour alimenter le tableau de bord du frontend.
2. **L'import CSV** : réception d'un fichier CSV, création d'une tâche d'import (`ImportJob`), comptage des lignes et suivi de la progression du traitement en arrière-plan.

## Configuration

La configuration se trouve dans le fichier :

`src/main/resources/application.yml`

**Connexion à la base de données :**

- URL : `jdbc:postgresql://localhost:5434/insights_db`
- Utilisateur : `user`
- Mot de passe : `password`

> **Note :** ces identifiants correspondent au conteneur Docker défini dans le `docker-compose.yml` racine.

## Prérequis

- Java 21 installé
- Maven (ou wrapper `mvnw` inclus)
- Un conteneur PostgreSQL en cours d'exécution sur le port `5434` (via `docker compose --profile dev up -d`)

## Démarrage local

Pour lancer le service sur le port **8084** :

```bash
# Sous Windows (PowerShell ou CMD)
.\mvnw.cmd spring-boot:run

# Sous macOS / Linux
./mvnw spring-boot:run
```

## API REST exposée

Les routes sont accessibles via la Gateway sur le port 8081.

| Méthode | Endpoint | Description |
|---|---|---|
| `GET` | `/api/v1/stats/overview` | Retourne les statistiques globales (total éléments, notes moyennes, etc.) |
| `POST` | `/api/v1/imports` | Lance un nouvel import CSV (reçoit un fichier `multipart/form-data` avec la clé `file`) |
| `GET` | `/api/v1/imports/{jobId}` | Suit la progression d'un import via son UUID |

## Tests et vérifications

Pour tester l'import via Postman (à travers la Gateway) :

1. **Méthode** : `POST` sur `http://localhost:8083/api/v1/imports`
2. **Body** : `form-data` avec la clé `file` et un fichier CSV en valeur.
3. Vous recevrez un JSON avec un `id` (jobId) et un statut `PROCESSING`.
4. Attendez 5 secondes, puis faites un `GET` sur `/api/v1/imports/{jobId}` pour voir le statut passer à `COMPLETED`.

## Observabilité

Le service expose les endpoints Actuator suivants pour la supervision :

- `/actuator/health` : état de santé du service.
- `/actuator/prometheus` : métriques pour Prometheus (configuré dans le dossier `monitoring/`).

## CI/CD

Ce service est testé et construit automatiquement par **GitHub Actions** lors des pull requests vers `main`.