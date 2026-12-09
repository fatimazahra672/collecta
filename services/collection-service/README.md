# Collection Service

Service CRUD des collections, contrôle de propriété à partir du sujet JWT et partage public par lien révocable.

| Propriété | Valeur |
| --- | --- |
| Port | `8082` |
| Base | `collections_db` (PostgreSQL, migrations Flyway) |
| Configuration | `DB_URL`, `DB_USER`, `DB_PASSWORD`, `JWKS_URI` |
| OpenAPI | [`openapi.yaml`](openapi.yaml) |

## Endpoints

| Méthode | Endpoint | Description |
| --- | --- | --- |
| `GET` | `/api/v1/collections` | Lister les collections de l'utilisateur |
| `POST` | `/api/v1/collections` | Créer une collection |
| `GET`, `PUT`, `DELETE` | `/api/v1/collections/{id}` | Lire, modifier ou supprimer |
| `GET` | `/api/v1/collections/count` | Compter les collections |
| `POST`, `DELETE` | `/api/v1/collections/{id}/share` | Créer/régénérer ou révoquer un lien public |
| `GET` | `/api/v1/public/collections/{shareToken}` | Consulter une collection partagée |
| `GET` | `/actuator/health` | Santé du service |
| `GET` | `/actuator/prometheus` | Métriques |

Les ressources d'un autre propriétaire ne sont pas divulguées et sont traitées comme introuvables. Le partage public n'expose pas les données privées.

## Développement et tests

La stack complète est décrite dans le [README racine](../../README.md#démarrage-rapide). Les tests unitaires et d'intégration se lancent depuis ce dossier :

```powershell
.\mvnw.cmd test
.\mvnw.cmd verify
```

`verify` peut nécessiter Docker pour Testcontainers. Pour exécuter directement avec `.\mvnw.cmd spring-boot:run`, configurez PostgreSQL et `JWKS_URI`; les valeurs Compose ne sont que des valeurs locales de démonstration.
