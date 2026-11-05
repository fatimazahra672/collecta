# 🔐 Auth Service

Microservice de gestion de l'authentification et des tokens pour la plateforme Collecta.

## Vue d'ensemble

Le service `auth-service` gère :

- l'inscription des utilisateurs ;
- la validation des identifiants ;
- la génération et la vérification de JWT ;
- la gestion des refresh tokens ;
- la sécurisation des accès via Spring Security.

## Objectifs

- Fournir une couche d'authentification centralisée ;
- Émettre des tokens sécurisés au format JWT ;
- Séparer la logique d'authentification des autres services ;
- Garantir un accès sécurisé et standardisé via l'API Gateway.

## Stack technique

| Élément | Technologie |
|---|---|
| Langage | Java 21 |
| Framework | Spring Boot |
| Sécurité | Spring Security |
| Base de données | PostgreSQL |
| Migrations | Flyway |
| JWT | RS256 + clés RSA |
| Hachage mot de passe | BCrypt |
| Conteneurisation | Docker |
| Build | Maven / `mvnw` |

## Structure du projet

```text
services/auth-service/
├── Dockerfile
├── HELP.md
├── README.md
├── mvnw
├── mvnw.cmd
├── pom.xml
├── src/
│   ├── main/
│   │   ├── java/com/collecta/auth/
│   │   │   ├── AuthServiceApplication.java
│   │   │   ├── config/
│   │   │   ├── controller/
│   │   │   ├── dto/
│   │   │   ├── entity/
│   │   │   ├── repository/
│   │   │   └── service/
│   │   └── resources/
│   │       ├── application.yml
│   │       ├── db/migration/
│   │       ├── keys/
│   │       ├── static/
│   │       └── templates/
│   └── test/java/com/collecta/auth/
└── target/
```

## Prérequis

Avant de lancer le service, vérifiez que vous avez installé :

- Java 21
- Maven ou `./mvnw`
- Docker
- PostgreSQL 16 (ou un équivalent local)
- OpenSSL pour générer les clés JWT

## Configuration

Les configurations principales sont définies dans :

- `src/main/resources/application.yml`
- `src/main/resources/db/migration/V1__init_auth.sql`
- `src/main/resources/keys/`

### Génération des clés RSA

```bash
mkdir -p src/main/resources/keys
openssl genpkey -algorithm RSA -out src/main/resources/keys/private.pem -pkeyopt rsa_keygen_bits:2048
openssl rsa -pubout -in src/main/resources/keys/private.pem -out src/main/resources/keys/public.pem
```

> Les fichiers PEM doivent rester hors du dépôt Git. Ils doivent être ajoutés dans le `.gitignore` et ne pas être commités.

## Démarrage local

### 1. Démarrer PostgreSQL

```bash
docker run --name collecta-postgres \
  -e POSTGRES_USER=collecta \
  -e POSTGRES_PASSWORD=collecta_password \
  -e POSTGRES_DB=auth_db \
  -p 5432:5432 \
  -d postgres:16-alpine
```

### 2. Lancer le service

```bash
./mvnw spring-boot:run
```

Le service démarre généralement sur :

```text
http://localhost:8080
```

## API REST

Toutes les routes sont préfixées par :

```text
/api/v1/auth
```

### Endpoints principaux

- `POST /api/v1/auth/register` : inscription d'un utilisateur
- `POST /api/v1/auth/login` : connexion et émission d'un JWT
- `POST /api/v1/auth/refresh` : renouvellement du token
- `POST /api/v1/auth/logout` : révocation du refresh token

### Exemple d'inscription

```bash
curl -X POST http://localhost:8080/api/v1/auth/register \
  -H "Content-Type: application/json" \
  -d '{"email":"test@collecta.com","password":"password123"}'
```

Réponse attendue :

```json
{
  "accessToken": "******"
}
```

## Base de données

Le service utilise une base `auth_db` avec des tables pour la gestion des comptes et des refresh tokens.

### Table `credentials`

| Colonne | Type | Description |
|---|---|---|
| `id` | UUID | Clé primaire |
| `user_id` | UUID | Identifiant logique utilisateur |
| `email` | VARCHAR(255) | Email unique |
| `password_hash` | VARCHAR(255) | Mot de passe chiffré |
| `role` | VARCHAR(32) | Rôle utilisateur |
| `failed_attempts` | INT | Nombre de tentatives échouées |
| `locked_until` | TIMESTAMPTZ | Date de déblocage |

### Table `refresh_tokens`

| Colonne | Type | Description |
|---|---|---|
| `id` | UUID | Clé primaire |
| `user_id` | UUID | Utilisateur concerné |
| `token_hash` | VARCHAR(255) | Hash du refresh token |
| `expires_at` | TIMESTAMPTZ | Date d'expiration |
| `revoked` | BOOLEAN | Token révoqué ou non |

## Sécurité

- Les mots de passe sont hachés avec BCrypt ;
- Les JWT sont signés avec un algorithme RS256 ;
- La clé privée sert à signer les tokens ;
- La clé publique permet la vérification des tokens ;
- Les secrets doivent être stockés de manière sécurisée en environnement de production.

## Tests

Pour lancer les tests :

```bash
./mvnw test
```

Les tests doivent couvrir :

- l'inscription ;
- la validation des entrées ;
- la génération de JWT ;
- la logique de sécurité ;
- les cas d'erreur.

## Docker

### Construire l'image

```bash
docker build -t collecta/auth-service:local .
```

### Lancer le conteneur

```bash
docker run --rm -p 8080:8080 \
  -e DB_URL=jdbc:postgresql://host.docker.internal:5432/auth_db \
  -e DB_USER=collecta \
  -e DB_PASSWORD=collecta_password \
  collecta/auth-service:local
```

## État du projet

### Implémenté

- [x] Scaffold Spring Boot
- [x] Configuration de l'application
- [x] Migration Flyway
- [x] Entités JPA
- [x] Repositories
- [x] Génération / lecture JWT
- [x] Sécurité Spring
- [x] Endpoint d'inscription
- [x] Dockerfile

### À venir

- [ ] Endpoint de connexion
- [ ] Endpoint de refresh token
- [ ] Endpoint de logout
- [ ] Publication JWKS
- [ ] Rate limiting
- [ ] Blocage de compte
- [ ] Tests d'intégration

## Références

- Cahier des charges Collecta
- Contrat OpenAPI à compléter
- Documentation interne du projet

## Licence

Ce projet est fourni dans le cadre du projet Collecta et suit les règles de développement du dépôt principal.
