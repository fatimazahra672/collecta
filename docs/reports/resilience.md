# Rapport de sécurité et de résilience : Collecta

Responsable : Fatima Zohra El Hamdani (Personne C), chantiers D4 (DevSecOps), D6 (supervision), D7 (résilience).
Environnement : Minikube (4 CPU, 6 Go, Calico), namespace `collecta-dev`, accès via `gateway-service` (port-forward `18085`).

## Synthèse

| ID | Scénario | Résultat | Statut |
| --- | --- | --- | --- |
| S-1 | JWT absent, falsifié, invalide, expiré | 401 dans tous les cas | Validé |
| S-2 | Collection d'un autre utilisateur | Non rejoué (contrôle de propriété implémenté par collection-service) | À rejouer |
| S-3 | Rafale de requêtes | 19 × 401 puis 21 × 429 | Validé (endpoint protégé) |
| S-4 | OWASP ZAP baseline | 0 alerte (62 règles PASS) | Validé |
| S-5 | NetworkPolicy | Pod extérieur bloqué, pod interne autorisé, PostgreSQL protégé | Validé |
| S-6 | Trivy sur les images | Scans automatisés en CI (SARIF), décompte des CRITICAL non relevé | Partiel |
| R-1 | Suppression d'un pod | Recréé en 1 s, Ready en 81 s | Partiel (objectif < 30 s non atteint) |
| R-2 | collection-service à 0 réplique | Circuit breaker présent dans item-service, non rejoué | À rejouer |
| R-3 | Latence 2 s (Toxiproxy) | Non réalisé | Non réalisé |
| R-4 | Redémarrage de PostgreSQL | Ready en 12 s, services reconnectés sans intervention | Validé |
| R-5 | Pic de trafic sur la gateway | Rate limiting actif (429) ; absence d'OOMKilled non relevée | Partiel |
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

## S-3 : limitation de débit

Le `RateLimitFilter` de la gateway applique 20 requêtes par fenêtre de 10 s et par IP. Il s'exécute avant Spring Security. Au-delà du quota : `429` avec `Retry-After`, `X-RateLimit-Limit` et `X-RateLimit-Remaining`, et incrément du compteur `collecta_gateway_ratelimit_rejected_total`.

Résultat d'une rafale de 40 requêtes sur `/api/v1/collections` : 19 réponses 401 (requêtes admises mais non authentifiées), puis 21 réponses 429.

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

Le workflow `security.yml` scanne le dépôt et les 8 images (7 services et le frontend), avec publication SARIF. Les contrôles sont actuellement en mode rapport (`exit-code 0`). Le décompte des vulnérabilités CRITICAL par image reste à relever dans les rapports.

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

Le rate limiting se déclenche (voir S-3). La vérification explicite de l'absence d'`OOMKilled` n'a pas été relevée ; commande à lancer après une charge :

```cmd
kubectl -n collecta-dev get pods
kubectl -n collecta-dev describe pod -l app.kubernetes.io/name=gateway-service | findstr /i "OOMKilled Last"
```

## Supervision

- Prometheus : 7 services sur 7 UP (découverte `kubernetes_sd`, `/actuator/prometheus`).
- Grafana : dashboard « Collecta - Vue globale » (services UP, requêtes/s, erreurs 5xx, latence, JVM, redémarrages, logs Loki).
- Alertes : `ServiceDown`, `HighErrorRate`, `HighLatency`, `PodRestarts`, `HighMemory` (5 règles inactives en fonctionnement normal).
- Logs : Loki et Promtail.

## Incident rencontré pendant les tests

Le disque de la machine de test (C:) s'est rempli à 100 % à cause du disque virtuel de Docker (53 Go). Conséquences observées : API Kubernetes instable, démarrages de pods en échec (sondes de démarrage, `CrashLoopBackOff`), HPA créant des répliques supplémentaires. Corrections : purge Docker, compactage du disque virtuel, recréation du cluster, suppression des HPA pendant la phase de test. Enseignement : prévoir au moins 10 Go libres et exécuter `docker builder prune` après les constructions d'images.

## Limites et actions restantes

- Rejouer S-2, R-2 et R-5 (vérification d'OOMKilled) ; relever les CRITICAL de S-6.
- Réaliser R-3 (Toxiproxy).
- Rendre les contrôles CI bloquants (Trivy `exit-code 1`, CVSS ≥ 7, quality gate Sonar).
- Alertmanager, panneau de latence p95, en-têtes de sécurité (HSTS, CSP) sur la gateway.