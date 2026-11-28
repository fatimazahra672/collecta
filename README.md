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
| Déploiement | Kubernetes (Minikube, kind en CI), Kustomize (base + overlays dev/staging/ci), Ingress NGINX, HPA |
| Tests de charge | k6 |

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
- `deploy/` : manifests Kubernetes (Kustomize : `base/`, `overlays/dev`, `overlays/staging`, `overlays/ci`, `scripts/`)
- `k6/` : tests de charge (smoke, load, hpa, stress) et résultats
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
- [x] Base Kubernetes (Kustomize) pour tous les services, PostgreSQL, MinIO et frontend, validée sur Minikube (sondes, HPA, PDB, rolling update, Ingress)
- [x] Déploiement et rollback automatisés en CI (kind, `deploy.yml`)
- [x] Tests de charge k6 et autoscaling HPA vérifié
- [ ] NetworkPolicy et namespace `monitoring` sur Kubernetes (Personne C, à étendre à tous les services)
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

## Avancement de la Personne B (Rachida Amourak)

Périmètre : `collection-service`, `item-service`, Docker / Compose, manifests Kubernetes (Kustomize, Ingress, HPA, sondes, volumes), déploiement CI/CD, tests de charge, interface des collections et items.

### Fait

- [x] `collection-service` : CRUD, contrôle de propriété (404 si la collection n'appartient pas à l'utilisateur), partage public par token révocable, tests unitaires et d'intégration (Testcontainers), JaCoCo ≥ 70 %, OpenAPI, README
- [x] `item-service` : CRUD des items, métadonnées JSONB, tags, recherche full-text + trigram, résilience vers `collection-service` (timeouts, retry, circuit breaker, 503), tests, OpenAPI, README
- [x] Jobs CI `collection-service` et `item-service` dans `.github/workflows/ci.yml`
- [x] Dockerfiles multi-stage (runtime jlink, utilisateur non-root, HEALTHCHECK), images ≈ 143 Mo (< 250 Mo), `.dockerignore` (aucun secret local dans l'image)
- [x] Services et bases ajoutés au Docker Compose (profil `app`), limites mémoire et CPU (512 Mo / 0,5 CPU par service Java, 128 Mo / 0,25 CPU pour le frontend, 0,5 CPU par base et MinIO)
- [x] Kubernetes : `deploy/base` + overlays `dev` / `staging` (namespaces `collecta-dev` / `collecta-staging`), PostgreSQL StatefulSet avec PVC, Deployments avec sondes startup / readiness / liveness, HPA (CPU 70 %, 1 à 3 pods), PDB, RollingUpdate (`maxUnavailable: 0`, `maxSurge: 1`), initContainer d'attente de PostgreSQL, Ingress `collecta.local`, `make k8s-up`
- [x] Kubernetes : tous les services (auth, user, collection, item, media, insights, gateway, frontend) et MinIO ; clés JWT fournies par le Secret `auth-keys` (hors image)
- [x] Script `deploy/scripts/deploy.sh` + workflow `deploy.yml` : validation kubeconform, déploiement sur cluster kind, smoke test, rollback automatique testé avec un tag inexistant (overlay `ci`)
- [x] Tests Kubernetes validés : rolling update sans coupure, rollback (`rollout undo`), HPA sous charge
- [x] Tests de charge k6 (profils smoke / load / hpa / stress, seuils) : résultats et montée en charge du HPA 1 → 2 → 1 documentés dans `k6/README.md`
- [x] Frontend Angular : pages collections et items (liste, détail, création / modification / suppression, notation par étoiles, éditeur de métadonnées)

### À faire

- [ ] Déploiement vers un vrai cluster de staging (kubeconfig en secret GitHub) et secrets de staging via la pipeline
- [ ] Frontend : pagination et filtres avancés, vue publique polie
- [ ] Figer le tag de l'image MinIO (aujourd'hui `latest`) et passer le frontend en URL relative `/api/v1` (avec la Personne A)
- [ ] ADR sur le runtime jlink, documentation finale et plan de repli Docker Compose
- [ ] Avec la Personne C : étendre les NetworkPolicy (`deploy/networkpolicies/`) à tous les services et créer le namespace `monitoring` (`deploy/monitoring/`)

## Structure du dépôt

```text
collecta/
├── .github/
│   └── workflows/
│       └── ci.yml
├── deploy/
│   ├── base/
│   ├── overlays/
│   │   ├── dev/
│   │   ├── staging/
│   │   └── ci/
│   └── scripts/
├── docs/
├── frontend/
├── k6/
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

Chaque service a sa base PostgreSQL (`postgres-collections` sur le port 5435, `postgres-items` sur le port 5436). Pour démarrer les deux bases :

```bash
docker compose --profile dev up -d postgres-collections postgres-items
```

Les services lisent `DB_URL`, `DB_USER` et `DB_PASSWORD` (variables d'environnement). Pour utiliser les bases Docker ci-dessus (utilisateur `user`, mot de passe `password`), créez un fichier local `src/main/resources/application-local.yml` (ignoré par Git) :

```yaml
spring:
  datasource:
    url: jdbc:postgresql://localhost:5435/collections_db   # 5436 / items_db pour item-service
    username: user
    password: password
```

puis lancez avec le profil `local` :

```bash
cd services/collection-service
./mvnw spring-boot:run -Dspring-boot.run.profiles=local
```

Les JWT sont validés avec le JWKS d'`auth-service` (`JWKS_URI`, par défaut `http://localhost:8080/.well-known/jwks.json`).

#### Clés JWT en local (Docker Compose)

`auth-service` ne contient plus de clés dans son image : Compose monte le dossier `./.keys` (ignoré par Git) dans le conteneur.

```bash
mkdir -p .keys
openssl genpkey -algorithm RSA -pkeyopt rsa_keygen_bits:2048 -out .keys/private.pem
openssl pkey -in .keys/private.pem -pubout -out .keys/public.pem
chmod 644 .keys/*.pem      # Linux / macOS : lisibles par l'utilisateur non-root du conteneur
```

Un autre dossier peut être utilisé avec `JWT_KEYS_DIR=/chemin/vers/cles`.

Pour démarrer le gateway et ses services dépendants (collections, items, médias, bases de données et MinIO) :

```bash
docker compose --profile app up -d --build gateway-service
```

### Déployer sur Kubernetes (Minikube)

Prérequis : Docker Desktop, `minikube`, `kubectl`.

```bash
make k8s-up                     # ou : sh deploy/scripts/k8s-up.sh dev
kubectl -n collecta-dev get pods
```

Le script démarre Minikube (`--cpus=4 --memory=6144 --cni=calico`), active les addons `ingress` et `metrics-server`, construit les images dans Minikube puis applique `deploy/overlays/dev`. Pour accéder à l'API depuis le poste :

```bash
kubectl -n ingress-nginx port-forward svc/ingress-nginx-controller 8080:80
curl -i -H "Host: collecta.local" http://localhost:8080/api/v1/collections   # 401 sans token
```

Mise à jour et retour arrière :

```bash
kubectl -n collecta-dev rollout restart deployment/item-service
kubectl -n collecta-dev rollout undo deployment/item-service
```

Prérequis : le Secret `auth-keys` (clés JWT) doit exister dans le namespace. Déploiement d'un tag et rollback automatique : `sh deploy/scripts/deploy.sh dev <tag>`. Tests de charge : voir `k6/README.md`.

Voir `deploy/README.md` pour la structure, le Secret `auth-keys`, la CI/CD et l'ajout d'un service. Les mots de passe des overlays sont des exemples de développement.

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
- `deploy/README.md` (Kubernetes, CI/CD, rollback)
- `k6/README.md` (tests de charge et résultats)

## Prochaines étapes

- [ ] compléter les services backend restants
- [ ] intégrer la gateway avec les services
- [ ] finaliser le frontend
- [ ] étendre les NetworkPolicy et déployer sur un vrai cluster de staging
- [ ] sécuriser et automatiser la chaîne de production
- [ ] enrichir la supervision avec alertes et dashboards

## Licence

Projet académique / open source, pensé pour un contexte de cours et de démonstration DevOps.