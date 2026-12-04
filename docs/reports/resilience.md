# Rapport de sécurité et de résilience : Collecta

Responsable : Fatima Zohra El Hamdani (Personne C), chantiers D4 (DevSecOps), D6 (supervision), D7 (résilience).
Environnement : Minikube (4 CPU, 6 Go, Calico), namespace `collecta-dev`, accès via `gateway-service` (port-forward `18085`).

## Synthèse

| ID | Scénario | Résultat | Statut |
| --- | --- | --- | --- |
| S-1 | JWT absent, falsifié, invalide, expiré | 401 dans tous les cas | Validé |
| S-2 | Collection d'un autre utilisateur | A lit sa collection (200), B reçoit 404, liste de B vide | Validé |
| S-3 | Rafale de requêtes | 20 × 401 puis 20 × 429 (rejoué sur le gateway Spring Boot 3.5.14) | Validé (endpoint protégé) |
| S-4 | OWASP ZAP baseline | 0 alerte (62 règles PASS) | Validé |
| S-5 | NetworkPolicy | Pod extérieur bloqué, pod interne autorisé, PostgreSQL protégé | Validé |
| S-6 | Trivy sur les images | Trivy bloquant en CI (CRITICAL/HIGH corrigeables) sur le dépôt et les 8 images ; exceptions documentées et datées dans `.trivyignore` | Validé |
| R-1 | Suppression d'un pod | Recréé en 1 s, Ready en 81 s | Partiel (objectif < 30 s non atteint) |
| R-2 | collection-service à 0 réplique | Circuit breaker présent dans item-service, non rejoué | À rejouer |
| R-3 | Latence 2 s (Toxiproxy) | Non réalisé | Non réalisé |
| R-4 | Redémarrage de PostgreSQL | Ready en 12 s, services reconnectés sans intervention | Validé |
| R-5 | Pic de trafic sur la gateway | Rate limiting actif (429) ; aucun OOMKilled sur les 10 pods après les rafales | Validé |
| R-6 | Image défectueuse et retour arrière | Couvert par la CD de la Personne B (`deploy.yml`, `rollout undo`) | Voir `deploy/README.md` |
| D-1 à D-4 | Disponibilité sous charge | Couverts par la Personne B (k6, HPA) | Voir `k6/README.md` |

## S-1 : authentification

Commandes (jeton valide obtenu par `POST /api/v1/auth/login`) :

```cmd
curl -s -o nul -w "%{http_code}\n" http://localhost:18085/api/v1/collections -H "Authorization: Bearer %TOKEN%"
curl -s -o nul -w "%{http_code}\n" http://localhost:18085/api/v1/collections
curl -s -o nul -w "%{http_code}\n" http://localhost:18085/api/v1/collections -H "Authorization: Bearer %TOKEN:~0,-5%XXXXX"
curl -s -o nul -w "%{http_code}\n" http://localhost:18085/api/v1/collections -H "Authorization: Bearer abc.def.ghi"
```

| Cas | Code obtenu | Attendu |
| --- | --- | --- |
| Jeton valide | 200 | 200 |
| Sans jeton | 401 | 401 |
| Jeton falsifié (signature modifiée) | 401 | 401 |
| Jeton invalide | 401 | 401 |
| Jeton expiré (durée de vie 15 min) | 401 | 401 |

Le cas du jeton expiré a été observé : un jeton obtenu environ 15 minutes plus tôt a reçu un 401 lors du test R-4.

Capture : `docs/reports/img/s1-jwt.png`.

## S-2 : isolation des collections

Deux utilisateurs de test (A et B). A crée une collection (`POST /api/v1/collections`, 201), puis chacun tente de la lire par son identifiant.

| Test | Code obtenu | Attendu |
| --- | --- | --- |
| A lit sa collection | 200 | 200 |
| B lit la collection de A | 404 | 403 ou 404 |
| Liste des collections de B | vide (`totalElements: 0`) | ne contient pas la collection de A |

collection-service répond 404 (et non 403) : l'existence de la collection d'un autre utilisateur n'est pas révélée.

## S-3 : limitation de débit

Le `RateLimitFilter` de la gateway applique 20 requêtes par fenêtre de 10 s et par IP. Il s'exécute avant Spring Security. Au-delà du quota : `429` avec `Retry-After`, `X-RateLimit-Limit` et `X-RateLimit-Remaining`, et incrément du compteur `collecta_gateway_ratelimit_rejected_total`.

Résultat d'une rafale de 40 requêtes sur `/api/v1/collections` : 20 réponses 401 (requêtes admises mais non authentifiées), puis 20 réponses 429. Le test a été rejoué après la migration du gateway vers Spring Boot 3.5.14.

Limite : le scénario demande 200 requêtes par minute sur l'endpoint public. Le test a été fait sur un endpoint protégé avec le même filtre, qui s'applique à toutes les routes hors `/actuator`.

## S-4 : OWASP ZAP

Scan baseline de la gateway : 0 alerte High, Medium, Low ou Informational, 62 règles PASS. Le scan n'est pas authentifié : les endpoints protégés répondent 401. Rapport : `docs/reports/zap/zap-gateway.html`.

## S-5 : NetworkPolicy

Règles : `00-default-deny` (tout refusé par défaut), `01-allow-dns`, `02` à `04` (Personne B : collection, item, PostgreSQL) et `05-collecta-apps.yaml` (complément : trafic interne au namespace, accès Prometheus et Ingress, accès PostgreSQL pour auth, user, media et insights, MinIO réservé à media-service).

| Test | Résultat |
| --- | --- |
| Pod du namespace `default` vers `collection-service:8082` | `wget: download timed out` (bloqué) |
| Pod du namespace `collecta-dev` vers `collection-service:8082` | `{"status":"UP"}` (autorisé) |
| Pod non autorisé vers `postgres:5432` | `Connection timed out` (bloqué) |

Vérification de non-régression : avec les règles actives, login et `GET /api/v1/collections` répondent 200 et les 10 pods restent `1/1 Running`.

Le fichier `05` est indispensable : sans lui, `default-deny-all` coupe auth, user, media, insights et la gateway.

## S-6 : Trivy

Le workflow `security.yml` scanne le dépôt et les 8 images (7 services et le frontend), avec publication SARIF. Les contrôles sont **bloquants** : une vulnérabilité CRITICAL ou HIGH déjà corrigeable (`--ignore-unfixed`) fait échouer le job.

Corrections apportées pour rendre les 8 images conformes :
- paquets de l'OS : `apk upgrade --no-cache` dans les 8 Dockerfiles ;
- dépendances Java : versions fixées dans les `pom.xml` (media-service : minio, bcprov, guava, snappy ; gateway-service : migration vers Spring Boot 3.5.14, jackson, micrometer, netty, spring-framework, bcprov).

Exceptions documentées dans `.trivyignore`, chacune avec justification et date d'expiration (`exp:`) :
- Angular 18 (fin de vie, correctifs uniquement en 19 et plus) : CVE du SSR, de l'hydratation, du XSRF et des pipes, non applicables car le frontend est compilé en fichiers statiques servis par nginx, sans SSR. Remédiation prévue : migration Angular 18 vers 20.
- spring-webflux (CVE-2026-47892, CVE-2026-47890) : le correctif n'existe qu'en Spring Framework 7 (Spring Boot 4). Le gateway n'utilise ni endpoints fonctionnels ni rendu de vues.

Après expiration d'une exception, la CVE bloque de nouveau la CI.

OWASP Dependency-Check (sur `main`, le lundi et à la demande) est aussi bloquant à partir de CVSS 7. Ses exceptions sont dans `dependency-check-suppressions.xml`, chacune avec justification et date d'expiration (2027-03-01) :
- faux positifs de correspondance par nom (CPE) : `micrometer-registry-prometheus` (CVE du serveur Prometheus), `angus-activation` (CVE du module SMTP de Jakarta Mail), `kotlin-stdlib` (CVE du compilateur Kotlin) ;
- composants non utilisés : LDAP embarqué de Spring Security, filtre gRPC de Spring Cloud Gateway ;
- CVE de Spring Framework 6.2 sans correctif open source (correctif en 6.2.20 réservé au support entreprise, ou en Spring Framework 7) : migration vers Spring Boot 4 prévue.

Corrigée par mise à jour : CVE-2026-47825 (Spring Cloud Gateway Server, version 4.3.5).


## R-1 : suppression d'un pod

```cmd
kubectl -n collecta-dev delete pod -l app.kubernetes.io/name=insights-service --wait=false
kubectl -n collecta-dev get pods -l app.kubernetes.io/name=insights-service -w
```

| Mesure | Valeur |
| --- | --- |
| Début | 11:07:34 |
| Nouveau pod créé | 1 s |
| Nouveau pod `1/1 Running` | 81 s |
| Objectif | < 30 s |

Le ReplicaSet recrée le pod immédiatement, mais le démarrage de Spring Boot (JVM) sur Minikube dépasse l'objectif. Aucune donnée n'est perdue : l'état est dans PostgreSQL. Pistes : au moins 2 répliques pour éviter toute coupure, davantage de CPU pour le pod, démarrage JVM allégé.

## R-4 : redémarrage de PostgreSQL

```cmd
kubectl -n collecta-dev delete pod postgres-0 --wait=false
kubectl -n collecta-dev get pods -w
```

- `postgres-0` est de nouveau `1/1 Running` en 12 s.
- Aucun autre pod n'a redémarré (compteurs de redémarrages inchangés).
- Après le redémarrage, `login` puis `GET /api/v1/collections` répondent 200 : auth-service et collection-service se sont reconnectés seuls.

## R-5 : pic de trafic

Après les rafales de S-3 (gateway) :

```cmd
kubectl -n collecta-dev get pods
kubectl -n collecta-dev describe pod -l app.kubernetes.io/name=gateway-service | findstr /i "OOMKilled Restart Last"
```

Résultat : les 10 pods sont `1/1 Running`, et aucun conteneur n'a le motif `OOMKilled`. Le gateway affiche un redémarrage (motif `Error`), survenu plus d'une heure avant les rafales : il n'est pas lié au pic de trafic.

## Supervision

- Prometheus : 7 services sur 7 UP (découverte `kubernetes_sd`, `/actuator/prometheus`).
- Grafana : dashboard « Collecta - Vue globale » (services UP, requêtes/s, erreurs 5xx, latence, JVM, redémarrages, logs Loki).
- Alertes : `ServiceDown`, `HighErrorRate`, `HighLatency`, `PodRestarts`, `HighMemory` (5 règles inactives en fonctionnement normal).
- Logs : Loki et Promtail.

## Incident rencontré pendant les tests

Le disque de la machine de test (C:) s'est rempli à 100 % à cause du disque virtuel de Docker (53 Go). Conséquences observées : API Kubernetes instable, démarrages de pods en échec (sondes de démarrage, `CrashLoopBackOff`), HPA créant des répliques supplémentaires. Corrections : purge Docker, compactage du disque virtuel, recréation du cluster, suppression des HPA pendant la phase de test. Enseignement : prévoir au moins 10 Go libres et exécuter `docker builder prune` après les constructions d'images.

## Limites et actions restantes

- R-2 (collection-service à 0 réplique) : à rejouer.
- R-3 (latence avec Toxiproxy) : non réalisé.
- Quality gate SonarCloud non bloquant.
- Alertmanager, panneau de latence p95, en-têtes de sécurité (HSTS, CSP) sur la gateway.
- Migration Angular 18 vers 20 et Spring Boot 4 (échéance des exceptions `.trivyignore` : 2027-03-01).
- `application.yml` du gateway : clés `spring.cloud.gateway.*` à renommer en `spring.cloud.gateway.server.webflux.*` (actuellement remappées automatiquement).