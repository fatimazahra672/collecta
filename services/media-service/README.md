# 🖼️ Media Service

Microservice de gestion des fichiers médias (images, avatars, couvertures) pour la plateforme Collecta.

## Vue d'ensemble

Le service `media-service` gère :

- l'upload d'images (JPEG, PNG, WebP, 5 Mo max) ;
- la génération automatique de vignettes (200px et 600px) ;
- le stockage dans MinIO (compatible S3) ;
- la génération d'URLs présignées pour l'accès sécurisé ;
- la suppression de fichiers (à venir).

## Stack technique

| Élément | Technologie |
| --- | --- |
| Langage | Java 21 |
| Framework | Spring Boot 4.0.9 |
| Stockage objet | MinIO (Chainguard) |
| Base de données | PostgreSQL 16 (`media_db`) |
| Migrations | Flyway |
| Génération vignettes | Thumbnailator |
| SDK S3 | MinIO Client 8.5.12 |
| Conteneurisation | Docker (multi-stage, non-root) |
| Tests | JUnit 5 + Mockito |

## Architecture interne

```text
services/media-service/
├── src/main/java/com/collecta/media/
│   ├── MediaServiceApplication.java
│   ├── config/
│   │   ├── MinioConfig.java
│   │   └── SecurityConfig.java
│   ├── controller/MediaController.java
│   ├── dto/
│   │   ├── MediaResponse.java
│   │   └── UploadUrlResponse.java
│   ├── entity/MediaFile.java
│   ├── repository/MediaFileRepository.java
│   └── service/MediaService.java
├── src/main/resources/
│   ├── application.yml
│   └── db/migration/V1__init_media.sql
└── Dockerfile
```

## 🚀 Démarrage local

### Prérequis

- Docker
- Java 21
- MinIO lancé

### 1. Démarrer MinIO

```bash
docker run -d --name collecta-minio \
  --user root \
  -p 9000:9000 -p 9001:9001 \
  -e MINIO_ROOT_USER=minioadmin \
  -e MINIO_ROOT_PASSWORD=minioadmin \
  -v minio_data:/data \
  cgr.dev/chainguard/minio:latest server /data --console-address ":9001"
```

### 2. Créer les buckets

Ouvrir la console MinIO sur `http://localhost:9001` (login : `minioadmin` / `minioadmin`).

Créer deux buckets : `media` et `thumbnails`.

### 3. Démarrer PostgreSQL

```bash
docker run --name collecta-postgres-media \
  -e POSTGRES_USER=collecta \
  -e POSTGRES_PASSWORD=collecta_password \
  -e POSTGRES_DB=media_db \
  -p 5435:5432 \
  -d postgres:16-alpine
```

### 4. Lancer le service

```bash
./mvnw spring-boot:run
```

Le service démarre sur `http://localhost:8088`.

## API REST

Toutes les routes sont préfixées par `/api/v1/media`.

> ⚠️ Authentification : comme pour `user-service`, la `gateway-service` valide le JWT et injecte l'UUID dans le header `X-User-Id`.

| Méthode | Endpoint | Description |
| --- | --- | --- |
| `POST` | `/api/v1/media/upload` | Upload direct avec génération de vignettes |
| `POST` | `/api/v1/media/upload-url` | Obtenir une URL présignée pour upload direct |
| `GET` | `/api/v1/public/media/{id}` | Lire une vignette référencée par un élément partagé |
| `GET` | `/api/v1/media/{id}` | Récupérer les URLs présignées (original + vignettes) |

### Exemple : upload d'image

```bash
curl -X POST http://localhost:8088/api/v1/media/upload \
  -H "X-User-Id: 11111111-1111-1111-1111-111111111111" \
  -F "file=@photo.jpg"
```

Réponse attendue :

```json
{
  "id": "57fb5909-...",
  "ownerId": "11111111-...",
  "objectKey": "originals/11111111-.../57fb5909-....jpg",
  "contentType": "image/jpeg",
  "size": 33485,
  "thumbnailSmallUrl": null,
  "thumbnailLargeUrl": null,
  "createdAt": "2026-11-07T18:11:17.969Z"
}
```

### Exemple : récupérer les URLs présignées

```bash
curl -H "X-User-Id: 11111111-1111-1111-1111-111111111111" \
  http://localhost:8088/api/v1/media/57fb5909-f886-4f6e-9041-b70311d46245
```

Réponse : JSON avec `objectKey`, `thumbnailSmallUrl`, `thumbnailLargeUrl` (URLs MinIO signées valables 1h).

## Base de données

### Table `media_files`

| Colonne | Type | Description |
| --- | --- | --- |
| `id` | `UUID` | Clé primaire |
| `owner_id` | `UUID` | Utilisateur propriétaire |
| `object_key` | `VARCHAR(500)` | Chemin MinIO (bucket `media`) |
| `content_type` | `VARCHAR(100)` | MIME type |
| `size` | `BIGINT` | Taille en octets |
| `thumbnail_small_key` | `VARCHAR(500)` | Chemin MinIO (bucket `thumbnails`, 200px) |
| `thumbnail_large_key` | `VARCHAR(500)` | Chemin MinIO (bucket `thumbnails`, 600px) |
| `created_at` | `TIMESTAMPTZ` | Date de création |

## Sécurité

- Buckets MinIO privés (pas d'accès public).
- Accès via URLs présignées avec expiration (15 min pour l'upload, 1h pour la lecture).
- Taille max : 5 Mo (configuré dans `application.yml`).
- Formats acceptés : à valider (actuellement tout `Content-Type` est accepté, à durcir).

## Tests

```bash
./mvnw test
```

Tests unitaires couvrant `MediaController` et `MediaService` (partiel, car `MinioClient` est une classe finale → tests d'intégration à venir).

## CI/CD

- Workflow : `../../.github/workflows/ci.yml`
- Déclencheur : modifications dans `services/media-service/`
- Job GitHub Actions : `media-service` (Build & Test + build Docker)
- Statut : ✅ Vert

## Docker

```bash
docker build -t collecta/media-service:local .
docker run --rm -p 8088:8088 \
  -e DB_URL=jdbc:postgresql://host.docker.internal:5435/media_db \
  -e MINIO_URL=http://host.docker.internal:9000 \
  -e MINIO_PUBLIC_URL=http://localhost:9000 \
  collecta/media-service:local
```

## État du projet

### Implémenté

- [x] Squelette Spring Boot (Java 21, Maven)
- [x] Configuration `application.yml` (MinIO + PostgreSQL)
- [x] Migration Flyway `V1__init_media.sql`
- [x] Entité et repository `MediaFile`
- [x] Client MinIO (`MinioConfig`)
- [x] Endpoint `POST /upload` (upload + vignettes 200px/600px)
- [x] Endpoint `POST /upload-url` (URL présignée)
- [x] Endpoint `GET /{id}` (URLs présignées)
- [x] Contrat OpenAPI (`openapi.yaml`)
- [x] Job CI GitHub Actions pour `media-service`
- [x] Dockerfile multi-stage (non-root, healthcheck)
- [x] Tests unitaires (Mockito)

### À venir

- [ ] Tests d'intégration Testcontainers (MinIO + PostgreSQL)
- [ ] Validation stricte des formats d'image (MIME magic bytes)
- [ ] Suppression d'images (`DELETE /{id}`)
- [ ] Manifests Kubernetes (avec Personne B)

## Références

- [openapi.yaml](./openapi.yaml) — contrat API du service media
- README racine du projet