cat > README.md << 'EOF'
# 📚 Collecta — Gestionnaire de collections personnelles

> Cataloguez, organisez et partagez vos collections (livres, films, jeux, objets) — Architecture microservices & DevOps.

---

## 🎯 Contexte du projet

**Sujet n°19 — DevOps**
Équipe : El Hamdani Fatima Zohra · Aya Bouibauan · Rachida Amourak

Collecta est une application microservices dont le cœur du projet est **la chaîne DevOps automatisée et sécurisée**. L'application s'exécute à **100% en local** (coût : 0 $) avec des outils open source.

---

## 🛠️ Stack technique

| Couche | Technologie |
|---|---|
| **Microservices** | Java 21 · Spring Boot 3.3+ · Spring Cloud Gateway · Resilience4j |
| **Frontend** | Angular 18+ · TypeScript · Tailwind CSS · nginx |
| **Données** | PostgreSQL 16 (JSONB, pg_trgm, full-text) · MinIO |
| **Conteneurs** | Docker · Docker Compose · Registre GHCR |
| **Orchestration** | Kubernetes via Minikube · Ingress NGINX · Kustomize |
| **CI/CD** | GitHub Actions · Runner auto-hébergé |
| **Sécurité** | SonarQube · Trivy · OWASP Dependency-Check · gitleaks · OWASP ZAP |
| **Supervision** | Prometheus · Alertmanager · Grafana · Loki · Promtail |
| **Tests** | JUnit 5 · Testcontainers · Newman · k6 · Toxiproxy |

---

## 🏗️ Architecture

L'application est composée de **7 microservices indépendants** (une base PostgreSQL par service) et d'un frontend Angular, exposés via un point d'entrée unique :

- 🚪 `gateway-service` : Routage, validation JWT, rate limiting, CORS
- 🔐 `auth-service` : Inscription, connexion, JWT RS256, JWKS
- 👤 `user-service` : Profils utilisateurs, avatars
- 🖼️ `media-service` : Upload d'images, vignettes, stockage MinIO
- 📚 `collection-service` : CRUD collections, partage public
- 🏷️ `item-service` : CRUD éléments (métadonnées JSONB), tags, recherche
- 📊 `insights-service` : Statistiques, import CSV asynchrone

> Toutes les communications inter-services se font en **REST/JSON** avec timeouts, retries et circuit breaker.

---

## 🚀 Démarrage rapide (Local)

### Prérequis
- Docker & Docker Compose
- Minikube, kubectl, Make (pour le déploiement Kubernetes)
- Java 21, Node 20, Maven (pour le développement local)

### Option 1 : Développement local (Docker Compose)
Idéal pour coder et tester les services individuellement.
```bash
docker compose --profile dev up -d
# Accès : http://localhost:8080 (frontend) / http://localhost:8081 (gateway)