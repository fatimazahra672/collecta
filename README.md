# Collecta

**Organisez vos collections, du premier objet au partage public.** Collecta est une application cloud-native de gestion de collections personnelles, construite autour de sept microservices et d'une chaîne DevOps complète.

[![CI](https://github.com/fatimazahra672/collecta/actions/workflows/ci.yml/badge.svg?branch=main)](https://github.com/fatimazahra672/collecta/actions/workflows/ci.yml)
[![Java 21](https://img.shields.io/badge/Java-21-orange.svg)](https://openjdk.org/projects/jdk/21/)
[![Spring Boot](https://img.shields.io/badge/Spring%20Boot-3.5%20to%204.x-brightgreen.svg)](https://spring.io/projects/spring-boot)
[![Angular 18](https://img.shields.io/badge/Angular-18-red.svg)](https://angular.dev/)
[![Docker](https://img.shields.io/badge/Docker-Compose-2496ED.svg)](https://www.docker.com/)
[![Kubernetes](https://img.shields.io/badge/Kubernetes-Kustomize-326CE5.svg)](https://kubernetes.io/)

## À propos

Collecta permet de cataloguer des livres, films, jeux ou tout autre type d'objet, d'ajouter des images et des métadonnées, de retrouver des éléments par recherche et de partager une collection publiquement. Ce projet académique met en pratique une architecture de microservices Java/Spring Boot, une interface Angular et des workflows de build, déploiement, sécurité et supervision.

## Architecture

```mermaid
flowchart LR
  UI[Angular 18] --> GW[API Gateway]
  GW --> AUTH[Auth]
  GW --> USER[User]
  GW --> COL[Collection]
  GW --> ITEM[Item]
  GW --> MEDIA[Media]
  GW --> INS[Insights]
  AUTH --> DBA[(PostgreSQL - auth)]
  USER --> DBU[(PostgreSQL - users)]
  COL --> DBC[(PostgreSQL - collections)]
  ITEM --> DBI[(PostgreSQL - items)]
  MEDIA --> DBM[(PostgreSQL - media)]
  MEDIA --> MINIO[(MinIO - objets)]
  INS --> DBN[(PostgreSQL - insights)]
  ITEM -. vérification de propriété .-> COL
  PROM[Prometheus] -. métriques .-> AUTH
  PROM -. métriques .-> USER
  PROM -. métriques .-> COL
  PROM -. métriques .-> ITEM
  PROM -. métriques .-> MEDIA
  PROM -. métriques .-> INS
  PROM -. métriques .-> GW
  GRAF[Grafana] --> PROM
  GRAF --> LOKI[Loki]
  PROMTAIL[Promtail] --> LOKI
```

Le navigateur accède aux API via la gateway. Les données métier sont réparties entre les bases PostgreSQL; les images et vignettes sont stockées dans MinIO. Prometheus collecte les métriques applicatives, tandis que Promtail envoie les logs à Loki et Grafana fournit les tableaux de bord.

| Service | Port | Responsabilité | Base / stockage |
| --- | ---: | --- | --- |
| `gateway-service` | 8085 | Routage, validation JWT, CORS, rate limiting | — |
| `auth-service` | 8080 | Inscription, connexion, tokens, JWKS | `auth_db` |
| `user-service` | 8081 | Profils utilisateurs | `users_db` |
| `media-service` | 8088 | Upload d'images, vignettes, URLs présignées | `media_db`, MinIO |
| `collection-service` | 8082 | Collections, partage public | `collections_db` |
| `item-service` | 8083 | Éléments, tags, recherche | `items_db` |
| `insights-service` | 8084 | Statistiques, import CSV | `insights_db` |

## Stack technique

| Domaine | Technologies |
| --- | --- |
| Backend | Java 21, Spring Boot 3.5.14–4.1.2, Spring Security, Spring Cloud Gateway |
| Frontend | Angular 18, TypeScript, Tailwind CSS |
| API | REST, JWT RS256 / JWKS, contrats OpenAPI |
| Données et fichiers | PostgreSQL 16, Flyway, MinIO (API compatible S3) |
| Conteneurs et orchestration | Docker, Docker Compose, Kubernetes, Kustomize, Minikube, kind |
| Observabilité | Prometheus, Grafana, Loki, Promtail |
| Tests et qualité | JUnit 5, Mockito, Testcontainers, JaCoCo, k6 |
| CI/CD et sécurité | GitHub Actions, Gitleaks, Trivy, OWASP Dependency-Check, SonarCloud, OWASP ZAP |

> Les versions diffèrent entre services; les fichiers `pom.xml` et `frontend/package.json` font foi pour chaque composant.

## Fonctionnalités clés

- Authentification et sessions avec JWT signés RS256, refresh tokens et publication JWKS.
- CRUD de collections et d'objets, avec vérification de propriété.
- Import d'images, génération de vignettes et stockage objet MinIO.
- Recherche textuelle tolérante aux fautes et gestion de tags.
- Statistiques de collection et import CSV asynchrone.
- Liens de partage public révocables.
- Supervision applicative et tests de charge/résilience.

## Démarrage rapide

### Prérequis

- Docker Desktop récent avec Docker Compose v2.
- OpenSSL pour créer une paire de clés JWT locale.
- Environ 6 Go de mémoire disponibles pour l'ensemble de la stack.

Dans PowerShell, depuis la racine du dépôt, préparez les clés de développement :

```powershell
New-Item -ItemType Directory -Force .jwt-keys | Out-Null
openssl genpkey -algorithm RSA -out .jwt-keys/private.pem -pkeyopt rsa_keygen_bits:2048
openssl rsa -pubout -in .jwt-keys/private.pem -out .jwt-keys/public.pem
```

Puis lancez l'application et la supervision :

```powershell
docker compose --profile app --profile monitoring up -d --build
docker compose ps
```

Accès locaux : frontend <http://localhost:4200>, API gateway <http://localhost:8085>, Grafana <http://localhost:3000>, Prometheus <http://localhost:9090>, console MinIO <http://localhost:9001>.

Pour arrêter les conteneurs sans supprimer les données :

```powershell
docker compose --profile app --profile monitoring down
```

Les profils sont intentionnels : `docker compose up` sans profil ne démarre pas la stack. Les valeurs d'identification présentes dans Docker Compose (PostgreSQL `user`/`password`, MinIO `minioadmin`/`minioadmin`, Grafana `admin`/`admin`) sont **des valeurs de démonstration locales uniquement**. Ne les réutilisez jamais hors d'un environnement jetable.

Pour le déploiement Kubernetes sur Minikube, les overlays et l'accès via Ingress, voir [`deploy/README.md`](deploy/README.md).

## Tests et couverture

Chaque service backend est un projet Maven autonome, avec son propre wrapper. Depuis le répertoire du service :

```powershell
.\mvnw.cmd test
.\mvnw.cmd verify
```

`verify` exécute également les tests d'intégration lorsqu'ils sont configurés (Docker peut être requis par Testcontainers). Les tests d'`auth-service` nécessitent des clés RSA de test générées localement; voir son [README](services/auth-service/README.md). Le rapport JaCoCo, lorsqu'il est produit par le service, se trouve dans `target/site/jacoco/index.html`. Pour compiler le frontend, lancez `npm run build` depuis [`frontend/`](frontend/README.md).

## CI/CD et DevSecOps

- [CI](.github/workflows/ci.yml) : détecte les services Java modifiés, exécute build/tests et construit leurs images.
- [Déploiement](.github/workflows/deploy.yml) : valide les manifests Kustomize puis déploie sur kind, avec smoke test et scénario de rollback.
- [Sécurité](.github/workflows/security.yml) : analyse de secrets, dépendances, images et configurations; SonarCloud est facultatif si son secret n'est pas configuré.

Les résultats détaillés sont disponibles dans les exécutions GitHub Actions et leurs artefacts. Les badges CI sont liés à la branche `main`.

## Supervision

Avec Docker Compose, ouvrez Grafana sur <http://localhost:3000> et Prometheus sur <http://localhost:9090>. Pour cette configuration locale seulement, Grafana utilise `admin` / `admin` et demande normalement de changer le mot de passe à la première connexion. Les alertes Prometheus sont visibles dans **Alerts**; les logs sont disponibles via Loki dans Grafana. Voir [`monitoring/README.md`](monitoring/README.md) pour les détails et le déploiement Kubernetes.

## Pourquoi ce projet ?

Collecta montre comment assembler des composants d'une application réelle en un parcours de livraison complet : développement de services isolés, intégration par API gateway, conteneurisation, déploiement Kustomize, contrôles DevSecOps, observabilité et validation de la résilience.

### Points forts techniques

- **Architecture** : sept services Spring Boot, routage centralisé, contrats d'API et bases de données séparées.
- **CI/CD** : tests et images ciblés par changements, déploiement Kubernetes automatisé et rollback vérifié.
- **Sécurité** : authentification JWT/JWKS, contrôles réseau Kubernetes et scans automatisés de secrets, images et dépendances.
- **Exploitation** : métriques Prometheus, dashboards Grafana, logs Loki/Promtail, alertes et scénarios de charge/résilience.

### Ce que l'équipe a appris

- Définir les frontières de service et gérer les appels inter-services défaillants.
- Construire des images et des manifests reproductibles pour les environnements locaux et CI.
- Vérifier les comportements de sécurité et de reprise, au-delà d'un simple build réussi.
- Rendre visibles la santé, la latence et les erreurs d'une stack distribuée.

## Documentation

- [Frontend Angular](frontend/README.md)
- [Déploiement Kubernetes](deploy/README.md)
- [Supervision](monitoring/README.md)
- [Tests de charge](k6/README.md)
- [Scénarios de résilience](docs/reports/resilience.md)
- Services : [auth](services/auth-service/README.md), [user](services/user-service/README.md), [media](services/media-service/README.md), [collection](services/collection-service/README.md), [item](services/item-service/README.md), [gateway](services/gateway-service/README.md), [insights](services/insights-service/README.md).

## Équipe

- El Hamdani Fatima Zohra — [GitHub](https://github.com/fatimazahra672)
- Aya Bouibauan — [GitHub](https://github.com/N-ostalgia)
- Rachida Amourak — [GitHub](https://github.com/RACHIDAAMOURAK)
