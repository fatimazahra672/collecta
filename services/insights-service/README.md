# Insights Service

Service de statistiques et d'import CSV asynchrone. Les traitements et états d'import sont persistés dans PostgreSQL.

| Propriété | Valeur |
| --- | --- |
| Port | `8084` |
| Base | `insights_db` (PostgreSQL) |
| Configuration | `DB_URL`, `DB_USER`, `DB_PASSWORD`, `JWKS_URI` |
| OpenAPI | [`openapi.yaml`](openapi.yaml) |

## Endpoints

| Méthode | Endpoint | Description |
| --- | --- | --- |
| `GET` | `/api/v1/stats/overview` | Statistiques générales |
| `GET` | `/api/v1/stats/details` | Statistiques détaillées |
| `POST` | `/api/v1/imports` | Lancer un import CSV (`multipart/form-data`, champ `file`) |
| `GET` | `/api/v1/imports/{jobId}` | Consulter l'état d'un import |
| `GET` | `/actuator/health` | Santé du service |
| `GET` | `/actuator/prometheus` | Métriques |

## Développement et tests

Le [Compose racine](../../README.md#démarrage-rapide) fournit PostgreSQL et l'application. Depuis ce dossier :

```powershell
.\mvnw.cmd test
.\mvnw.cmd verify
```

Pour un lancement Maven autonome, configurez `DB_URL`, `DB_USER`, `DB_PASSWORD` et le JWKS d'auth-service selon `src/main/resources/application.yml`. Le service démarre sur le port `8084`.
