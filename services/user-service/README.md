# 👤 User Service

Microservice de gestion des profils utilisateurs pour la plateforme Collecta.

## Vue d'ensemble

Le service `user-service` gère :

- la création de profils lors de l'inscription via `auth-service` ;
- la consultation du profil personnel ;
- la modification du profil (`username`, `email`) ;
- la suppression du compte ;
- l'association d'un avatar via `media-service` ;
- la validation des données d'entrée.

## Stack technique

| Élément | Technologie |
| --- | --- |
| Langage | Java 21 |
| Framework | Spring Boot 4.0.9 |
| Sécurité | Spring Security 7 |
| Base de données | PostgreSQL 16 (`users_db`) |
| Migrations | Flyway |
| Build | Maven / `mvnw` |
| Tests | JUnit 5 + Mockito |
| Conteneurisation | Docker (multi-stage, non-root) |

## Architecture interne

```text
services/user-service/
├── src/main/java/com/collecta/user/
│   ├── UserServiceApplication.java
│   ├── config/SecurityConfig.java
│   ├── controller/UserController.java
│   ├── dto/
│   │   ├── CreateProfileRequest.java
│   │   ├── UpdateProfileRequest.java
│   │   └── ProfileResponse.java
│   ├── entity/Profile.java
│   ├── repository/ProfileRepository.java
│   └── service/ProfileService.java
├── src/main/resources/
│   ├── application.yml
│   └── db/migration/V1__init_users.sql
└── Dockerfile
```

## 🚀 Démarrage local

### Prérequis

- Docker
- Java 21
- Maven (ou utiliser `./mvnw`)

### 1. Démarrer PostgreSQL

```bash
docker run --name collecta-postgres-users \
  -e POSTGRES_USER=collecta \
  -e POSTGRES_PASSWORD=collecta_password \
  -e POSTGRES_DB=users_db \
  -p 5434:5432 \
  -d postgres:16-alpine
```

> Note : le port `5434` évite les conflits avec `auth-service`, qui utilise `5433`.

### 2. Lancer le service

```bash
./mvnw spring-boot:run
```

Le service démarre sur `http://localhost:8081`. Flyway crée automatiquement la table `profiles`.

## API REST

Toutes les routes sont préfixées par `/api/v1/users`.

> ⚠️ Authentification : dans l'architecture finale, la `gateway-service` valide le JWT et injecte l'UUID de l'utilisateur dans le header `X-User-Id`. Toutes les routes `/me` attendent ce header.

| Méthode | Endpoint | Description |
| --- | --- | --- |
| `POST` | `/api/v1/users` | Créer un profil (appelé par `auth-service` ou la `gateway`) |
| `GET` | `/api/v1/users/me` | Récupérer son profil (header `X-User-Id` requis) |
| `PATCH` | `/api/v1/users/me` | Modifier son profil |
| `DELETE` | `/api/v1/users/me` | Supprimer son compte |
| `PATCH` | `/api/v1/users/me/avatar` | Associer un avatar (`mediaId`) |

### Exemples

#### Créer un profil

```bash
curl -X POST http://localhost:8081/api/v1/users \
  -H "Content-Type: application/json" \
  -d '{"userId":"11111111-1111-1111-1111-111111111111","email":"aya@collecta.com","username":"aya"}'
```

#### Récupérer son profil

```bash
curl -H "X-User-Id: 11111111-1111-1111-1111-111111111111" \
  http://localhost:8081/api/v1/users/me
```

#### Modifier son profil

```bash
curl -X PATCH http://localhost:8081/api/v1/users/me \
  -H "X-User-Id: 11111111-1111-1111-1111-111111111111" \
  -H "Content-Type: application/json" \
  -d '{"username":"aya_updated"}'
```

#### Supprimer son compte

```bash
curl -X DELETE http://localhost:8081/api/v1/users/me \
  -H "X-User-Id: 11111111-1111-1111-1111-111111111111"
```

Retour attendu : `204 No Content`.

## Base de données

Le service utilise la base `users_db` avec une table principale.

### Table `profiles`

| Colonne | Type | Description |
| --- | --- | --- |
| `id` | `UUID` | Clé primaire (= `user_id` dans `auth-service`) |
| `username` | `VARCHAR(255)` | Nom d'utilisateur unique |
| `email` | `VARCHAR(255)` | Email |
| `avatar_media_id` | `UUID` | Référence à `media-service` (nullable) |
| `created_at` | `TIMESTAMPTZ` | Date de création |
| `updated_at` | `TIMESTAMPTZ` | Date de dernière mise à jour (auto via `@PreUpdate`) |

## Sécurité

- L'authentification est déléguée à `auth-service` (émission JWT RS256).
- La validation du JWT est déléguée à `gateway-service`.
- `user-service` fait confiance au header `X-User-Id` injecté par la gateway (aucun JWT n'est décodé ici).
- La validation des entrées est assurée via Jakarta Bean Validation (`@NotBlank`, `@Email`, `@Size`, etc.).

## Tests

### Lancer les tests

```bash
./mvnw test
```

Résultats actuels : 17 tests unitaires (5 `UserControllerTest` + 12 `ProfileServiceTest`) + 1 test d'intégration (désactivé dans la CI).

## CI/CD

Ce service est testé et construit automatiquement par GitHub Actions à chaque PR et push sur `main`.

- Workflow : `../../.github/workflows/ci.yml`
- Déclencheur : modifications dans `services/user-service/`
- Étapes : Java 21, tests, rapport JaCoCo, build Docker
- Statut : ✅ Vert

Le workflow filtre par chemin : seuls les services modifiés sont rebuildés.

## Docker

### Construire l'image

```bash
docker build -t collecta/user-service:local .
```

### Lancer le conteneur

```bash
docker run --rm -p 8081:8081 \
  -e DB_URL=jdbc:postgresql://host.docker.internal:5434/users_db \
  -e DB_USER=collecta \
  -e DB_PASSWORD=collecta_password \
  collecta/user-service:local
```

## Observabilité

Endpoints Actuator exposés :

- `/actuator/health` (liveness / readiness)
- `/actuator/info`
- `/actuator/prometheus`

## État du projet

### Implémenté ✅

- [x] Squelette Spring Boot (Java 21, Maven)
- [x] Configuration `application.yml`
- [x] Migration Flyway `V1__init_users.sql`
- [x] Entité et repository `Profile`
- [x] Endpoints `POST /users`, `GET/PATCH/DELETE /me`, `PATCH /me/avatar`
- [x] Validation des entrées (`@Valid`)
- [x] Configuration Spring Security
- [x] Dockerfile multi-stage (non-root, healthcheck)
- [x] Tests unitaires (17 tests, Mockito)
- [x] Workflow CI GitHub Actions (test, JaCoCo, Docker build)

### À venir ⏳

- [ ] Validation JWT locale (via JWKS de `auth-service`)
- [ ] Tests d'intégration avec Testcontainers
- [ ] Métriques métier (nombre de profils créés, etc.)
- [ ] Manifests Kubernetes (avec Personne B)

## Références

- Contrat OpenAPI
- README racine du projet

## Licence

Projet académique — 100 % open source, coût d'infrastructure 0 $.
