# Supervision locale

La stack d'observabilité rassemble **Prometheus** (métriques et alertes), **Grafana** (dashboards), **Loki** (agrégation de logs) et **Promtail** (collecte des logs de conteneurs). Les métriques des sept services Spring Boot sont exposées par Actuator sur `/actuator/prometheus`.

## Démarrage avec Docker Compose

Depuis la racine du dépôt, une fois les clés JWT locales créées comme décrit dans le [README racine](../README.md) :

```powershell
docker compose --profile app --profile monitoring up -d --build
```

| Outil | Adresse | Identifiants locaux |
| --- | --- | --- |
| Grafana | <http://localhost:3000> | `admin` / `admin` (développement uniquement) |
| Prometheus | <http://localhost:9090> | aucun |
| Loki | <http://localhost:3100> | aucun |

Le dashboard doit être ouvert dans Grafana après connexion. Les règles définies dans [`prometheus/alerts.yml`](prometheus/alerts.yml) couvrent notamment l'indisponibilité des services, les erreurs HTTP 5xx, la latence, les redémarrages de pods et la mémoire JVM. Prometheus les évalue selon `evaluation_interval` dans [`prometheus/prometheus.yml`](prometheus/prometheus.yml).

Les identifiants Compose et l'exposition de ces ports sont uniquement destinés au poste de développement. Ne publiez pas cette configuration directement sur Internet; changez les identifiants et ajoutez un contrôle d'accès pour tout environnement partagé.

## Déploiement Kubernetes

Les manifests dédiés sont dans `deploy/monitoring/`. Appliquez-les depuis la racine :

```powershell
kubectl apply -k deploy/monitoring
kubectl -n monitoring get pods
```

Dans deux terminaux distincts, ouvrez les interfaces :

```powershell
kubectl -n monitoring port-forward svc/prometheus 9090:9090
kubectl -n monitoring port-forward deploy/grafana 3000:3000
```

Consultez ensuite Prometheus sur <http://localhost:9090> et Grafana sur <http://localhost:3000>. Les manifests actuels laissent Grafana utiliser son compte initial `admin` / `admin`; c'est uniquement une configuration de démonstration et le mot de passe doit être changé avant tout usage partagé. Les détails d'installation figurent également dans [`deploy/README.md`](../deploy/README.md).

## Ajouter une règle d'alerte

Ajoutez une règle Prometheus au groupe `collecta-alerts` dans `prometheus/alerts.yml`. Une règle doit préciser une expression pertinente, une durée `for`, un label de sévérité et des annotations utiles :

```yaml
- alert: ExampleAlert
  expr: up == 0
  for: 2m
  labels:
    severity: warning
  annotations:
    summary: "Description courte de l'alerte"
    description: "Contexte et condition de déclenchement."
```

Validez la syntaxe et la configuration avec `promtool check rules monitoring/prometheus/alerts.yml` si `promtool` est disponible, puis redémarrez/rechargez Prometheus et vérifiez l'alerte dans **Alerts**. Adaptez toujours l'expression aux métriques réellement exposées par le service.
