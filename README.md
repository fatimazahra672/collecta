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
| Supervision | Prometheus, Grafana, Loki, Promtail |
| Sécurité (DevSecOps) | Gitleaks, Trivy, OWASP Dependency-Check, SonarCloud, OWASP ZAP |
| Tests | JUnit 5, Mockito, Maven |
| Déploiement | Kubernetes (Minikube / kind), Kustomize (base + overlays dev/staging/ci), Ingress NGINX, HPA |
| Tests de charge | k6 |

## Architecture actuelle

Le projet est organisé autour de plusieurs services backend, avec un dossier dédié à l'infrastructure et à l'observabilité :

- `services/auth-service/` : service d'authentification et gestion JWT
- `services/user-service/` : gestion des profils utilisateurs
- `services/media-service/` : upload et stockage de médias / avatars
- `services/collection-service/` : gestion des collections (CRUD, contrôle de propriété, partage public) — port 8082, base `collections_db`
- `services/item-service/` : gestion des objets/items d'une collection (métadonnées JSONB, tags, recherche full-text + trigram) — port 8083, base `items_db`
- `services/gateway-service/` : point d'entrée unique (routage, validation JWT, rate limiting) — port 8085
- `services/insights-service/` : statistiques et import CSV asynchrone (Goodreads, Letterboxd) — port 8084, base `insights_db`
- `frontend/` : application cliente
- `monitoring/` : configuration Prometheus, Grafana, Loki
- `deploy/` : manifests Kubernetes (Kustomize : `base/`, `overlays/dev|staging|ci`, `scripts/`)
- `deploy/monitoring/` : Prometheus, Grafana, Loki et Promtail sur Kubernetes (namespace `monitoring`)
- `security/` : éléments de sécurité / scans
- `k6/` : tests de charge (voir `k6/README.md`)
- `tests/` : tests d'intégration et de résilience

## État du projet

### Services et composants

- [x] Infrastructure de base du repository
- [x] Pipeline CI GitHub Actions configurée pour détecter les services modifiés
- [x] Workflow CI avec jobs de build/test par service
- [x] Service `auth-service` avec configuration, tests et Dockerfile
- [x] Service `user-service` avec configuration, tests et Dockerfile
- [x] Service `media-service` avec configuration, tests, Dockerfile et contrat OpenAPI
- [x] Service `gateway-service` : routage, validation JWT, rate limiting (429), métriques, tests
- [x] Service `collection-service` : CRUD, contrôle de propriété, partage public, tests, Dockerfile et contrat OpenAPI
- [x] Service `item-service` : CRUD, JSONB, tags, recherche, résilience (timeout / retry / circuit breaker), tests, Dockerfile et contrat OpenAPI
- [x] Service `insights-service` : statistiques, import CSV asynchrone, 26 tests, JaCoCo
- [ ] Frontend intégré dans l'architecture globale
- [x] Kubernetes (Kustomize) : PostgreSQL, MinIO, les 7 services et le frontend, validé sur Minikube (10 pods prêts, sondes, HPA, PDB, rolling update, rollback, Ingress)
- [x] Déploiement CI sur kind avec rollback automatique (`deploy.yml`)
- [x] Tests de charge k6 et autoscaling HPA validés
- [x] Namespace `monitoring` sur Kubernetes : Prometheus (7/7 services UP), Grafana, Loki, Promtail
- [x] Alertes Prometheus (ServiceDown, HighErrorRate, HighLatency, PodRestarts, HighMemory)
- [x] Pipeline DevSecOps (`security.yml`) : Gitleaks, Trivy, Dependency-Check, SonarCloud ; scan OWASP ZAP
- [x] NetworkPolicy validées (`deploy/networkpolicies/` : refus par défaut, règles par service, scénario S-5)

### Vérification CI/CD

La pipeline principale est définie dans `.github/workflows/ci.yml`.

Elle suit le principe suivant :

- détection des services modifiés ;
- exécution des jobs uniquement pour les services impactés ;
- build Maven ;
- exécution des tests (unitaires et intégration Testcontainers) et contrôle de couverture JaCoCo ;
- publication des rapports ;
- build de l'image Docker associée.

Le déploiement est géré par `.github/workflows/deploy.yml` : validation des manifests (`kubeconform`), puis, sur `main`, déploiement sur un cluster kind avec images taguées par SHA, smoke tests et test de rollback.

La sécurité est gérée par `.github/workflows/security.yml` (à chaque push et PR sur `main`, et chaque lundi) : détection de secrets (Gitleaks), scan du dépôt et des 8 images Docker (Trivy), CVE des dépendances Maven (OWASP Dependency-Check, sur `main`, le lundi et à la demande) et analyse statique avec couverture (SonarCloud).

Ces contrôles sont **bloquants** : un secret commité, une vulnérabilité CRITICAL ou HIGH déjà corrigeable (Trivy) ou un score CVSS ≥ 7 (Dependency-Check) fait échouer le job. Les exceptions (faux positifs, composants non utilisés, CVE sans correctif open source) sont documentées, justifiées et datées dans `.trivyignore` et `dependency-check-suppressions.xml` ; elles expirent le 2027-03-01, après quoi la CVE bloque de nouveau la CI.

## Avancement de Rachida Amourak

Périmètre : `collection-service`, `item-service`, Docker / Compose, manifests Kubernetes (Kustomize, Ingress, HPA, sondes, volumes), CI/CD, tests de charge, interface collections/items.

### Fait

- [x] `collection-service` : CRUD, contrôle de propriété (404 si la collection n'appartient pas à l'utilisateur), partage public par token révocable, tests unitaires et d'intégration (Testcontainers), JaCoCo ≥ 70 %, OpenAPI, README
- [x] `item-service` : CRUD des items, métadonnées JSONB, tags, recherche full-text + trigram, résilience vers `collection-service` (timeouts, retry, circuit breaker, 503), tests, OpenAPI, README
- [x] Jobs CI `collection-service` et `item-service` dans `.github/workflows/ci.yml`
- [x] Dockerfiles multi-stage (runtime jlink, utilisateur non-root, HEALTHCHECK), images ≈ 143 Mo (< 250 Mo), `.dockerignore` (aucun secret local dans l'image)
- [x] Docker Compose : services et bases (profil `app`), limites CPU et mémoire sur tous les services applicatifs, bases et MinIO
- [x] Kubernetes : `deploy/base` + overlays `dev` / `staging` / `ci`, PostgreSQL et MinIO en StatefulSet, les 7 services et le frontend, sondes, RollingUpdate, HPA (collection, item, gateway), PDB, Ingress `collecta.local`, clés JWT via Secret `auth-keys`, `make k8s-up`
- [x] Tests Kubernetes : rolling update sans coupure, image cassée puis `rollout undo`, HPA sous charge (1 → 2 pods puis retour à 1)
- [x] CI/CD : `deploy.yml` (validation des manifests, déploiement kind taggé par SHA, smoke tests, rollback automatique)
- [x] Tests de charge k6 : 468 parcours, 4232 requêtes, 0 erreur, p95 API 94 ms (voir `k6/README.md`)
- [x] Frontend collections / items : menus statut et type, note par étoiles, éditeur de métadonnées clé/valeur, repli des images
- [x] Documentation finale (`deploy/README.md`), plan de repli Docker Compose testé et validé, retrait des tâches frontend terminées

### À faire (Évolutions futures / Limites)

- [x] Avec Fatima Zohra : validation des NetworkPolicy (`deploy/networkpolicies/`, scénario S-5) et déploiement du namespace `monitoring`.
- [ ] R-6 (image défectueuse et retour arrière) : preuve du scénario via `deploy.yml` (`rollout undo`) à joindre au rapport `docs/reports/resilience.md`.
- [ ] Déploiement sur un vrai cluster de staging (hors périmètre du rendu académique, la CI tourne sur kind).

## Avancement de la Personne C (Fatima Zohra El Hamdani)

Périmètre : `gateway-service`, `insights-service`, DevSecOps (D4), supervision (D6), tests de résilience (D7), interface statistiques / import CSV.

### Fait

- [x] `gateway-service` : routage de `/api/v1/**` vers les 6 services, validation JWT via le JWKS d'`auth-service` (routes publiques : `/auth/**`, `/public/**`, `/.well-known/**`, `/actuator/**`)
- [x] Rate limiting par IP (`RateLimitFilter`) : 20 requêtes / 10 s, au-delà `429` avec `Retry-After` et `X-RateLimit-*`, compteur Prometheus des rejets, configurable via `collecta.rate-limit`, 6 tests unitaires
- [x] `insights-service` : `POST /imports`, `GET /imports/{jobId}`, `GET /stats/overview`, `GET /stats/collections/{id}` ; import CSV asynchrone avec détection automatique Goodreads / Letterboxd, suivi dans `import_jobs`
- [x] Tests `insights-service` : 26 tests (`CsvParserTest`, `ImportServiceTest` avec Mockito), couverture JaCoCo, jobs CI gateway et insights en `mvn verify`
- [x] Supervision (`deploy/monitoring/`) : Prometheus avec découverte automatique des pods (7/7 services UP), Grafana provisionné (dashboard « Collecta - Vue globale » : services UP, requêtes/s, erreurs 5xx, latence, JVM, redémarrages, logs), Loki + Promtail
- [x] Métriques `/actuator/prometheus` exposées sur les 7 services
- [x] 5 alertes Prometheus : `ServiceDown`, `HighErrorRate`, `HighLatency`, `PodRestarts`, `HighMemory`
- [x] Pipeline `security.yml` : Gitleaks (historique complet, `.gitleaks.toml`), Trivy (dépôt + 8 images, rapports SARIF), OWASP Dependency-Check (cache NVD, rapports HTML), SonarCloud
- [x] Scan OWASP ZAP baseline de la gateway : 0 alerte (`docs/reports/zap/zap-gateway.html`)
- [x] Contrôles de sécurité bloquants en CI : Gitleaks, Trivy (CRITICAL/HIGH corrigeables, dépôt + 8 images), Dependency-Check (CVSS ≥ 7), exceptions documentées et datées (`.trivyignore`, `dependency-check-suppressions.xml`)
- [x] Correction des CVE : `apk upgrade` dans les 8 Dockerfiles, dépendances Java fixées dans `media-service`, migration de `gateway-service` vers Spring Boot 3.5.14 / Spring Cloud 2025.0
- [x] NetworkPolicy complémentaires (`deploy/networkpolicies/05-collecta-apps.yaml`) : trafic interne, accès Prometheus et Ingress, PostgreSQL et MinIO réservés aux services concernés
- [x] Scénarios joués sur Minikube (détail dans `docs/reports/resilience.md`) :

| ID | Scénario | Résultat |
| --- | --- | --- |
| S-1 | API sans JWT, JWT falsifié, invalide, expiré | 401 dans tous les cas (200 avec un JWT valide) |
| S-2 | Collection d'un autre utilisateur | 404 pour l'utilisateur B, liste de B vide |
| S-3 | Rafale de requêtes sur la gateway | 20 × 401 puis 20 × 429 |
| S-4 | Scan OWASP ZAP baseline | 0 alerte HIGH |
| S-5 | NetworkPolicy | Pod extérieur bloqué, pod interne autorisé, PostgreSQL protégé |
| S-6 | Trivy et Dependency-Check | Contrôles bloquants en CI, exceptions documentées |
| R-1 | `kubectl delete pod` (insights-service) | Pod recréé en 1 s, Ready en 81 s (démarrage JVM sur Minikube) |
| R-2 | `collection-service` à 0 réplique | `item-service` renvoie 503 (circuit breaker), lectures non concernées, reprise automatique (201) au retour du service |
| R-3 | Latence de 2 s (Toxiproxy) | 503 borné (2,2 s puis < 0,2 s), lecture des items toujours en 200, pas de panne en cascade |
| R-4 | Redémarrage de PostgreSQL | Ready en 12 s, services reconnectés sans redémarrage manuel |
| R-5 | Pic de trafic sur la gateway | Rate limiting actif (429), aucun OOMKilled |

### À faire (Évolutions futures / Limites)

- [ ] Faire valider par Rachida Amourak le correctif HTTP/1.1 de `item-service` (déjà dans `main`) et rendre configurable le timeout de lecture vers `collection-service` (2 s trop juste sur un poste chargé).
- [ ] Rendre le login tolérant à une panne de `user-service` (appel synchrone depuis `auth-service`).
- [ ] Alertmanager pour l'envoi des notifications, panneau de latence p95, en-têtes de sécurité (HSTS, CSP) sur la gateway.
- [ ] R-1 : temps de reprise > 30 s à cause du démarrage de la JVM ; piste : 2 répliques minimum pour éviter toute coupure.
- [ ] Migration Angular 18 vers 20 et Spring Boot 4 : les exceptions de sécurité correspondantes expirent le 2027-03-01.
- [ ] `gateway-service` : renommer les clés `spring.cloud.gateway.*` en `spring.cloud.gateway.server.webflux.*` (aujourd'hui remappées automatiquement par Spring Cloud 2025.0).

## Limites connues

- **Environnement local** : Le déploiement se fait sur Minikube (dev) et `kind` (CI), pas sur un cluster de production distant.
- **Frontend** : L'URL de l'API est en dur sur `localhost:8085`, ce qui nécessite des `port-forwards` en local.
- **Secrets** : Les mots de passe des overlays sont des exemples de développement. En production, une gestion de secrets (Vault, SealedSecrets) serait nécessaire.

## Structure du dépôt

```text
collecta/
├── .github/
│   └── workflows/
│       ├── ci.yml
│       ├── deploy.yml
│       └── security.yml
├── deploy/
│   ├── base/
│   ├── monitoring/
│   ├── overlays/
│   │   ├── dev/
│   │   ├── staging/
│   │   └── ci/
│   └── scripts/
├── docs/
├── k6/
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

Tous les services ont un profil : `docker compose up -d` seul ne démarre rien.

```bash
docker compose --profile dev up -d      # bases PostgreSQL + MinIO + monitoring
docker compose --profile app up -d --build   # application complète
```

`auth-service` lit ses clés JWT depuis un dossier hors dépôt (`JWT_KEYS_DIR`, par défaut `./.jwt-keys`, ignoré par Git) contenant `private.pem` et `public.pem` lisibles (chmod 644). Ne jamais les commiter.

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

Pour démarrer le gateway et ses services dépendants (collections, items, médias, bases de données et MinIO) :

```bash
docker compose --profile app up -d --build gateway-service
```

### Déployer sur Kubernetes (Minikube)

Prérequis : Docker Desktop, `minikube`, `kubectl`.

```bash
# 1) créer le namespace et le Secret des clés JWT (voir deploy/README.md)
make k8s-up                     # ou : sh deploy/scripts/k8s-up.sh dev
kubectl -n collecta-dev get pods
```

Le script démarre Minikube (`--cpus=4 --memory=6144 --cni=calico`), active les addons `ingress` et `metrics-server`, construit les images dans Minikube puis applique `deploy/overlays/dev`. Pour accéder à l'API depuis le poste :

```bash
kubectl -n ingress-nginx port-forward svc/ingress-nginx-controller 8080:80
curl -i -H "Host: collecta.local" http://localhost:8080/api/v1/collections   # 401 sans token
```

Le frontend appelle `http://localhost:8085/api/v1` : ouvrir aussi des port-forwards vers `gateway-service` (8085), `frontend` (4200) et `minio` (9000).

Mise à jour et retour arrière :

```bash
kubectl -n collecta-dev rollout restart deployment/item-service
kubectl -n collecta-dev rollout undo deployment/item-service
```

Le déploiement continu (kind, images taguées SHA, rollback automatique) est décrit dans `deploy/README.md`. Tests de charge : `k6/README.md`. Voir `deploy/README.md` pour la structure et l'ajout d'un service. Les mots de passe des overlays sont des exemples de développement.

### Supervision (Prometheus, Grafana, Loki)

```bash
kubectl apply -k deploy/monitoring
kubectl -n monitoring port-forward svc/prometheus 9090:9090     # http://localhost:9090
kubectl -n monitoring port-forward deploy/grafana 3000:3000     # http://localhost:3000
```

Le dashboard « Collecta - Vue globale » et les sources Prometheus / Loki sont provisionnés automatiquement. Les alertes sont visibles sur http://localhost:9090/alerts.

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
- `docs/reports/resilience.md` (scénarios de sécurité et de résilience)
- `.trivyignore` et `dependency-check-suppressions.xml` (exceptions de sécurité documentées)
- `docs/reports/zap/zap-gateway.html` (rapport OWASP ZAP)


## Licence

Projet académique / open source, pensé pour un contexte de cours et de démonstration DevOps.