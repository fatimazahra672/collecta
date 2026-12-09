# Item Service

Service des éléments de collection : métadonnées JSONB, tags, recherche textuelle et statistiques. Vérifie auprès de `collection-service` la propriété lors des écritures; les lectures des éléments n'ont pas besoin de cet appel inter-service.

| Propriété | Valeur |
| --- | --- |
| Port | `8083` |
| Base | `items_db` (PostgreSQL 16, JSONB et `pg_trgm`) |
| Configuration | `DB_URL`, `DB_USER`, `DB_PASSWORD`, `JWKS_URI`, `COLLECTION_SERVICE_URL` |
| OpenAPI | [`openapi.yaml`](openapi.yaml) |

## Endpoints

| Méthode | Endpoint | Description |
| --- | --- | --- |
| `GET`, `POST` | `/api/v1/collections/{collectionId}/items` | Lister/rechercher ou ajouter des éléments |
| `DELETE` | `/api/v1/collections/{collectionId}/items` | Supprimer les éléments de la collection |
| `GET`, `PUT`, `DELETE` | `/api/v1/items/{id}` | Lire, modifier ou supprimer un élément |
| `GET` | `/api/v1/items/count`, `/api/v1/items/counts` | Compter les éléments |
| `GET` | `/api/v1/items/stats/average-rating` | Note moyenne |
| `GET` | `/api/v1/items/stats/by-rating` | Répartition par note |
| `GET` | `/api/v1/items/stats/by-month` | Répartition par mois |
| `GET`, `POST` | `/api/v1/tags` | Lister ou créer des tags |
| `DELETE` | `/api/v1/tags/{id}` | Supprimer un tag |
| `GET` | `/api/v1/public/collections/{shareToken}/items` | Lire les éléments d'une collection partagée |
| `GET` | `/actuator/health` | Santé du service |
| `GET` | `/actuator/prometheus` | Métriques |

## Développement et tests

Utilisez le [Compose racine](../../README.md#démarrage-rapide) pour démarrer la stack et ses bases. Depuis ce dossier :

```powershell
.\mvnw.cmd test
.\mvnw.cmd verify
```

`verify` peut nécessiter Docker pour Testcontainers. Le démarrage autonome avec `.\mvnw.cmd spring-boot:run` nécessite PostgreSQL (avec `pg_trgm`), le JWKS d'auth-service et `COLLECTION_SERVICE_URL`. En cas d'indisponibilité du service collection, les écritures concernées peuvent répondre `503`; les lectures locales restent disponibles.
