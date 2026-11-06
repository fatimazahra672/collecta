# 🔐 Auth Service

Microservice d'authentification et de gestion des tokens pour la plateforme Collecta.

## Vue d'ensemble

Le service `auth-service` gère :

- l'inscription des utilisateurs ;
- la validation des identifiants ;
- la génération et la vérification de JWT signés en RS256 ;
- la gestion des refresh tokens, stockés sous forme hachée ;
- la révocation des sessions ;
- la publication des clés publiques via JWKS ;
- la sécurisation des accès avec Spring Security.

## Stack technique

| Élément | Technologie |
| --- | --- |
| Langage | Java 21 |
| Framework | Spring Boot 4.0.9 |
| Sécurité | Spring Security 7 |
| Base de données | PostgreSQL 16 |
| Migrations | Flyway |
| JWT | RS256, avec JJWT 0.12.6 |
| Hachage des mots de passe | BCrypt |
| JWKS | Nimbus JOSE + JWT |
| Conteneurisation | Docker (multi-stage, utilisateur non-root) |
| Build | Maven / Maven Wrapper |
| Tests | JUnit 5, Mockito et JaCoCo |

## Structure du projet

```text
services/auth-service/
├── Dockerfile
├── openapi.yaml
├── pom.xml
├── mvnw
├── mvnw.cmd
└── src/
    ├── main/
    │   ├── java/com/collecta/auth/
    │   │   ├── AuthServiceApplication.java
    │   │   ├── config/SecurityConfig.java
    │   │   ├── controller/
    │   │   │   ├── AuthController.java
    │   │   │   └── JwksController.java
    │   │   ├── dto/
    │   │   ├── entity/
    │   │   ├── repository/
    │   │   └── service/
    │   └── resources/
    │       ├── application.yml
    │       ├── db/migration/
    │       └── keys/
    └── test/
        ├── java/com/collecta/auth/
        └── resources/keys/
```

## Prérequis

- Java 21 ;
- Docker ;
- PostgreSQL 16, ou Docker pour le démarrer ;
- OpenSSL pour générer les clés JWT ;
- Maven, facultatif si vous utilisez le Maven Wrapper inclus.

## Configuration

La configuration principale se trouve dans [`src/main/resources/application.yml`](src/main/resources/application.yml). La migration initiale de la base se trouve dans `src/main/resources/db/migration/`.

Le service attend les clés RSA dans `src/main/resources/keys/`. Générez-les depuis le répertoire `services/auth-service` :

```bash
mkdir -p src/main/resources/keys
openssl genpkey -algorithm RSA \
  -out src/main/resources/keys/private.pem \
  -pkeyopt rsa_keygen_bits:2048
openssl rsa -pubout \
  -in src/main/resources/keys/private.pem \
  -out src/main/resources/keys/public.pem
```

> **Important :** ne versionnez jamais la clé privée. En production, les clés doivent être fournies par un mécanisme de gestion de secrets, par exemple un Kubernetes Secret.

## Démarrage local

### 1. Démarrer PostgreSQL

```bash
docker run --name collecta-postgres \
  -e POSTGRES_USER=collecta \
  -e POSTGRES_PASSWORD=collecta_password \
  -e POSTGRES_DB=auth_db \
  -p 5433:5432 \
  -d postgres:16-alpine
```

Le port hôte `5433` évite les conflits avec une instance PostgreSQL locale utilisant `5432`.

### 2. Lancer le service

Sur macOS ou Linux :

```bash
./mvnw spring-boot:run
```

Sur Windows PowerShell :

```powershell
.\mvnw.cmd spring-boot:run
```

Le service démarre sur <http://localhost:8080>. Flyway applique automatiquement les migrations au démarrage.

## API REST

Les routes d'authentification sont préfixées par `/api/v1/auth`. Le endpoint JWKS est exposé séparément.

| Méthode | Endpoint | Description |
| --- | --- | --- |
| `POST` | `/api/v1/auth/register` | Inscrire un utilisateur |
| `POST` | `/api/v1/auth/login` | Authentifier un utilisateur et émettre des tokens |
| `POST` | `/api/v1/auth/refresh` | Renouveler l'access token |
| `POST` | `/api/v1/auth/logout` | Révoquer un refresh token |
| `GET` | `/.well-known/jwks.json` | Publier la clé publique (JWKS) |

Le contrat complet est disponible dans [`openapi.yaml`](openapi.yaml).

### Inscription

```bash
curl -X POST http://localhost:8080/api/v1/auth/register \
  -H "Content-Type: application/json" \
  -d '{"email":"test@collecta.com","password":"password123"}'
```

### Connexion

```bash
curl -X POST http://localhost:8080/api/v1/auth/login \
  -H "Content-Type: application/json" \
  -d '{"email":"test@collecta.com","password":"password123"}'
```

### Renouvellement du token

```bash
curl -X POST http://localhost:8080/api/v1/auth/refresh \
  -H "Content-Type: application/json" \
  -d '{"refreshToken":"<refresh-token>"}'
```

### Déconnexion

```bash
curl -X POST http://localhost:8080/api/v1/auth/logout \
  -H "Content-Type: application/json" \
  -d '{"refreshToken":"<refresh-token>"}'
```

### Clés publiques JWKS

```bash
curl http://localhost:8080/.well-known/jwks.json
```

Exemple de réponse :

```json
{
  "keys": [
    {
      "kty": "RSA",
      "e": "AQAB",
      "kid": "auth-key-1",
      "n": "<public-key-modulus>"
    }
  ]
}
```

## Base de données

Le service utilise la base `auth_db`, avec notamment les tables suivantes :

### `credentials`

| Colonne | Type | Description |
| --- | --- | --- |
| `id` | UUID | Clé primaire |
| `user_id` | UUID | Identifiant logique de l'utilisateur |
| `email` | `VARCHAR(255)` | Adresse e-mail unique |
| `password_hash` | `VARCHAR(255)` | Mot de passe haché avec BCrypt |
| `role` | `VARCHAR(32)` | Rôle utilisateur (`USER` par défaut) |
| `failed_attempts` | INT | Nombre de tentatives de connexion échouées |
| `locked_until` | TIMESTAMPTZ | Date et heure de fin du verrouillage |

### `refresh_tokens`

| Colonne | Type | Description |
| --- | --- | --- |
| `id` | UUID | Clé primaire |
| `user_id` | UUID | Identifiant de l'utilisateur |
| `token_hash` | `VARCHAR(255)` | Hash SHA-256 du refresh token |
| `expires_at` | TIMESTAMPTZ | Date et heure d'expiration |
| `revoked` | BOOLEAN | Indique si le token a été révoqué |

## Sécurité

- Les mots de passe sont hachés avec BCrypt.
- Les JWT sont signés en RS256.
- Les access tokens ont une durée de vie de 15 minutes.
- Les refresh tokens expirent après 7 jours et sont stockés sous forme hachée (SHA-256).
- La déconnexion révoque le refresh token.
- Les autres services peuvent valider les JWT à l'aide de la clé publiée via JWKS.
- Les clés privées ne doivent pas être versionnées.

## Tests

Lancer les tests :

```bash
./mvnw test
```

Sur Windows PowerShell :

```powershell
.\mvnw.cmd test
```

Générer le rapport JaCoCo :

```bash
./mvnw test jacoco:report
```

Le rapport est généré dans `target/site/jacoco/index.html`.

Les tests unitaires existants couvrent notamment `AuthController`, `JwtService` et `RefreshTokenService`. Les tests d'intégration avec Testcontainers sont prévus.

## Docker

Construire l'image depuis le répertoire du service :

```bash
docker build -t collecta/auth-service:local .
```

L'image utilise un build multi-stage avec Maven et Java 21, exécute l'application avec un utilisateur non-root et configure un health check sur `/actuator/health`.

Lancer le conteneur (exemple pour un shell Bash) :

```bash
docker run --rm -p 8080:8080 \
  -e DB_URL=jdbc:postgresql://host.docker.internal:5433/auth_db \
  -e DB_USER=collecta \
  -e DB_PASSWORD=collecta_password \
  -v "$(pwd)/src/main/resources/keys:/app/keys" \
  collecta/auth-service:local
```

## Observabilité

Les endpoints Actuator exposés sont :

- `/actuator/health` — état de santé et probes ;
- `/actuator/info` — informations sur l'application ;
- `/actuator/prometheus` — métriques destinées à Prometheus.

## CI/CD

Ce service est testé et construit automatiquement par GitHub Actions lors des pull requests vers `main` et des pushs sur `main`.

- **Workflow** : [`../../.github/workflows/ci.yml`](../../.github/workflows/ci.yml)
- **Déclencheur** : modifications apportées à `services/auth-service/`
- **Étapes** : Java 21, génération des clés RSA, tests, rapport JaCoCo et build Docker
- **Statut** : ✅ Vert

Le workflow filtre les fichiers modifiés afin de ne reconstruire que les services concernés.

## État du projet

### Implémenté

- [x] Squelette Spring Boot avec Java 21 et Maven
- [x] Configuration de l'application, de la datasource, de Flyway et d'Actuator
- [x] Migration initiale `V1__init_auth.sql`
- [x] Entités et repositories `Credential` et `RefreshToken`
- [x] Génération et lecture des JWT RS256
- [x] Configuration Spring Security et BCrypt
- [x] Endpoints d'inscription, de connexion, de renouvellement et de déconnexion
- [x] Endpoint JWKS `/.well-known/jwks.json`
- [x] Stockage haché des refresh tokens (SHA-256)
- [x] Dockerfile multi-stage avec utilisateur non-root et health check
- [x] Contrat OpenAPI
- [x] Tests unitaires
- [x] Workflow CI GitHub Actions pour les tests, JaCoCo et le build Docker

### À venir

- [ ] Rate limiting sur `/login`
- [ ] Verrouillage de compte après plusieurs échecs de connexion
- [ ] Tests d'intégration avec Testcontainers et PostgreSQL
- [ ] Vérification de la couverture JaCoCo avec Java 21
- [ ] Métriques métier (par exemple, nombre d'inscriptions)

## Definition of Done

Conformément au cahier des charges §18 :

- [x] Code couvert par des tests unitaires (18 tests)
- [x] Contrat OpenAPI à jour
- [x] Image Docker se construit (multi-stage, non-root)
- [x] Le service démarre avec `docker compose up` (testé)
- [x] Les métriques et logs sont exposés via Actuator
- [x] Le pipeline CI GitHub Actions est vert
- [ ] Les manifests Kubernetes sont fournis (avec B)
- [ ] Le dashboard Grafana est configuré (avec C)

## Références

- [Contrat OpenAPI](openapi.yaml)
- [README racine du projet](../../README.md)

## Licence

Projet académique — open source.
