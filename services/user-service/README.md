# User Service

Service de profils : création, lecture, modification, suppression de compte et association d'avatar. Dans le parcours via gateway, l'identité validée est transmise dans `X-User-Id`.

| Propriété | Valeur |
| --- | --- |
| Port | `8081` |
| Base | `users_db` (PostgreSQL) |
| Configuration | `DB_URL`, `DB_USER`, `DB_PASSWORD` |
| OpenAPI | [`openapi.yaml`](openapi.yaml) |

## Endpoints

| Méthode | Endpoint | Description |
| --- | --- | --- |
| `POST` | `/api/v1/users` | Créer un profil |
| `GET` | `/api/v1/users/me` | Lire le profil courant |
| `PATCH` | `/api/v1/users/me` | Modifier le profil |
| `DELETE` | `/api/v1/users/me` | Supprimer le profil |
| `PATCH` | `/api/v1/users/me/avatar` | Associer un média |
| `GET` | `/actuator/health` | Santé du service |
| `GET` | `/actuator/prometheus` | Métriques |

> Les opérations `/me` nécessitent un `X-User-Id` de confiance, normalement injecté par la gateway après validation du JWT. Ne rendez pas directement ce service accessible à des clients non fiables.

## Développement et tests

Pour démarrer PostgreSQL et l'application ensemble, utilisez le [Compose racine](../../README.md#démarrage-rapide). Pour les tests du service, depuis ce dossier :

```powershell
.\mvnw.cmd test
.\mvnw.cmd verify
```

Pour démarrer hors Compose avec `.\mvnw.cmd spring-boot:run`, configurez d'abord `DB_URL`, `DB_USER` et `DB_PASSWORD` pour une instance PostgreSQL locale. Le contrat est décrit dans [`openapi.yaml`](openapi.yaml).
