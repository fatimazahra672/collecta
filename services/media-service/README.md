# Media Service

Service d'upload et de consultation des images et avatars. Les métadonnées sont persistées dans PostgreSQL; les objets et vignettes sont stockés dans MinIO. Les identifiants de démonstration MinIO de la configuration locale (`minioadmin`) sont réservés au développement et ne sont pas des identifiants sûrs.

| Propriété | Valeur |
| --- | --- |
| Port | `8088` |
| Dépendances | PostgreSQL `media_db`, MinIO |
| Configuration | `DB_URL`, `DB_USER`, `DB_PASSWORD`, `MINIO_URL`, `MINIO_PUBLIC_URL`, `MINIO_ACCESS_KEY`, `MINIO_SECRET_KEY`, `MINIO_REGION` |
| OpenAPI | [`openapi.yaml`](openapi.yaml) |

## Endpoints

| Méthode | Endpoint | Description |
| --- | --- | --- |
| `POST` | `/api/v1/media/upload` | Envoyer une image et créer les vignettes |
| `POST` | `/api/v1/media/upload-url` | Obtenir une URL d'upload présignée |
| `GET` | `/api/v1/media/{id}` | Obtenir les URLs présignées d'un média |
| `GET` | `/api/v1/public/media/{id}` | Lire un média destiné à un partage public |
| `GET` | `/actuator/health` | Santé du service |
| `GET` | `/actuator/prometheus` | Métriques |

Les appels privés via la gateway utilisent le `X-User-Id` injecté après validation du JWT.

## Développement et tests

Le moyen le plus simple de démarrer PostgreSQL, MinIO et l'application est le [Compose racine](../../README.md#démarrage-rapide). Tests, depuis ce dossier :

```powershell
.\mvnw.cmd test
.\mvnw.cmd verify
```

Pour `.\mvnw.cmd spring-boot:run`, fournissez une base et MinIO accessibles, puis définissez les variables de configuration ci-dessus. La taille maximale d'upload est configurable dans `src/main/resources/application.yml`; ne supposez pas que les limites de développement conviennent à la production.
