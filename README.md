# Collecta

Application de gestion de collections personnelles, développée selon une architecture microservices et pensée comme démonstrateur DevOps / cloud-native.

## Vue d'ensemble

Collecta vise à offrir une plateforme de gestion de collections (livres, films, jeux, objets, etc.) avec une architecture décomposée en services indépendants, un point d'entrée unique via une gateway, ainsi qu'une chaîne CI/CD et des outils de supervision et de sécurité intégrés.

Le dépôt contient aujourd’hui un socle de microservices Java Spring Boot, les fichiers de configuration de déploiement, les outils de monitoring et la pipeline GitHub Actions pour le build et les tests des services modifiés.

## Équipe

- El Hamdani Fatima Zohra
- Aya Bouibauan
- Rachida Amourak

## Stack technique

| Couche | Technologie |
| --- | --- |
| Microservices | Java 21, Spring Boot, Spring Security |
| API / Gateway | Spring Cloud Gateway |
| Base de données | PostgreSQL 16 |
| Stockage objet | MinIO |
| Conteneurisation | Docker, Docker Compose |
| CI/CD | GitHub Actions |
| Supervision | Prometheus, Grafana, Loki |
| Tests | JUnit 5, Mockito, Maven |
| Déploiement | Kubernetes manifests, Kustomize, overlays |

## Architecture actuelle

Le projet est organisé autour de plusieurs services backend, avec un dossier dédié à l'infrastructure et à l'observabilité :

- `services/auth-service/` : service d'authentification et gestion JWT
- `services/user-service/` : gestion des profils utilisateurs
- `services/media-service/` : upload et stockage de médias / avatars
- `services/collection-service/` : gestion des collections (CRUD, contrôle de propriété, partage public) — port 8082, base `collections_db`
- `services/item-service/` : gestion des objets/items d'une collection (métadonnées JSONB, tags, recherche full-text + trigram) — port 8083, base `items_db`
- `services/gateway-service/` : point d'entrée unique / routage
- `services/insights-service/` : statistiques et analyses
- `frontend/` : application cliente
- `monitoring/` : configuration Prometheus, Grafana, Loki
- `deploy/` : manifests / overlays Kubernetes
- `security/` : éléments de sécurité / scans
- `tests/` : tests de charge, intégration et résilience

## État du projet

### Services et composants

- [x] Infrastructure de base du repository
- [x] Pipeline CI GitHub Actions configurée pour détecter les services modifiés
- [x] Workflow CI avec jobs de build/test par service
- [x] Service `auth-service` avec configuration, tests et Dockerfile
- [x] Service `user-service` avec configuration, tests et Dockerfile
- [x] Service `media-service` avec configuration, tests, Dockerfile et contrat OpenAPI
- [ ] Service `gateway-service` finalisé et intégré à la chaîne complète
- [x] Service `collection-service` : CRUD, contrôle de propriété, partage public, tests, Dockerfile et contrat OpenAPI
- [x] Service `item-service` : CRUD, JSONB, tags, recherche, résilience (timeout / retry / circuit breaker), tests, Dockerfile et contrat OpenAPI
- [ ] Service `insights-service` finalisé
- [ ] Frontend intégré dans l'architecture globale
- [ ] Déploiement Kubernetes complet et validé
- [ ] Surveillance et alerting complets

### Vérification CI/CD

La pipeline principale est définie dans `.github/workflows/ci.yml`.

Elle suit le principe suivant :

- détection des services modifiés ;
- exécution des jobs uniquement pour les services impactés ;
- build Maven ;
- exécution des tests (unitaires et intégration Testcontainers) et contrôle de couverture JaCoCo ;
- publication des rapports ;
- build de l'image Docker associée.

## Structure du dépôt

```text
collecta/
├── .github/
│   └── workflows/
│       └── ci.yml
├── deploy/
├── docs/
├── frontend/
├── monitoring/
├── security/
├── services/
│   ├── auth-service/
│   ├── user-service/
│   ├── media-service/
│   ├── collection-service/
│   ├── item-service/
│   ├── gateway-service/
│   ├── insights-service/
│   └── ...
├── tests/
├── .gitignore
├── docker-compose.yml
├── Makefile
├── README.md
└── ...
```

## Démarrage rapide

### Prérequis

- Docker
- Docker Compose
- Java 21
- Maven ou `./mvnw`
- (optionnel) Kubernetes / Minikube pour les déploiements ciblés

### Lancer l'infrastructure locale

```bash
docker compose up -d
```

### Lancer un service

Exemple pour `media-service` :

```bash
cd services/media-service
./mvnw spring-boot:run
```

### Lancer collection-service et item-service

Chaque service a sa base PostgreSQL (`postgres-collections` sur le port 5434, `postgres-items` sur le port 5435). Pour démarrer les deux bases :

```bash
docker compose --profile dev up -d postgres-collections postgres-items
```

Les services lisent `DB_URL`, `DB_USER` et `DB_PASSWORD` (variables d'environnement). Pour utiliser les bases Docker ci-dessus (utilisateur `user`, mot de passe `password`), créez un fichier local `src/main/resources/application-local.yml` (ignoré par Git) :

```yaml
spring:
  datasource:
    url: jdbc:postgresql://localhost:5434/collections_db   # 5435 / items_db pour item-service
    username: user
    password: password
```

puis lancez avec le profil `local` :

```bash
cd services/collection-service
./mvnw spring-boot:run -Dspring-boot.run.profiles=local
```

Les JWT sont validés avec le JWKS d'`auth-service` (`JWKS_URI`, par défaut `http://localhost:8080/.well-known/jwks.json`).

Pour démarrer le gateway et ses services dépendants (collections, items, médias, bases de données et MinIO) :

```bash
docker compose --profile app up -d --build gateway-service
```

### Lancer les tests

```bash
./mvnw test     # tests unitaires
./mvnw verify   # + tests d'intégration (Docker requis) + couverture JaCoCo
```

## Documentation technique

Les services contiennent généralement leur propre README et leur contrat OpenAPI :

- `services/auth-service/README.md`
- `services/user-service/README.md`
- `services/media-service/README.md`
- `services/collection-service/README.md`
- `services/item-service/README.md`

## Prochaines étapes

- [ ] compléter les services backend restants
- [ ] intégrer la gateway avec les services
- [ ] finaliser le frontend
- [ ] valider les déploiements Kubernetes
- [ ] sécuriser et automatiser la chaîne de production
- [ ] enrichir la supervision avec alertes et dashboards

## Licence

Projet académique / open source, pensé pour un contexte de cours et de démonstration DevOps.