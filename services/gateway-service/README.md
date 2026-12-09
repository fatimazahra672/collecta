# Gateway Service

Point d'entrée HTTP du backend Collecta. La gateway route les requêtes vers les six autres services, valide les JWT avec le JWKS d'auth-service et applique un rate limit configuré.

| Propriété | Valeur |
| --- | --- |
| Port | `8085` |
| Base de données | Aucune |
| Configuration | `JWKS_URI`, `AUTH_SERVICE_URL`, `USER_SERVICE_URL`, `COLLECTION_SERVICE_URL`, `ITEM_SERVICE_URL`, `MEDIA_SERVICE_URL`, `INSIGHTS_SERVICE_URL` |
| OpenAPI | [`openapi.yaml`](openapi.yaml) |

## Routes exposées

| Chemin | Service cible |
| --- | --- |
| `/api/v1/auth/**`, `/.well-known/jwks.json` | Auth |
| `/api/v1/users/**` | User |
| `/api/v1/media/**`, `/api/v1/public/media/**` | Media |
| `/api/v1/collections/**`, `/api/v1/public/collections/**` | Collection / Item |
| `/api/v1/items/**`, `/api/v1/tags/**` | Item |
| `/api/v1/stats/**`, `/api/v1/imports/**` | Insights |

Les routes publiques nécessaires (auth, JWKS et partages publics) ne demandent pas de JWT. Les routes privées sont authentifiées; la gateway transmet l'identité aux services qui en ont besoin.

## Développement et tests

Le [Compose racine](../../README.md#démarrage-rapide) démarre la gateway avec les services cibles. Pour les tests isolés, depuis ce dossier :

```powershell
.\mvnw.cmd test
.\mvnw.cmd verify
```

Pour un lancement local (`.\mvnw.cmd spring-boot:run`), configurez les URLs des services et le JWKS. Santé et métriques : `/actuator/health` et `/actuator/prometheus`; les routes Actuator peuvent être inspectées sur `/actuator/gateway/routes` selon la configuration locale.
