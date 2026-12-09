# Auth Service

Service d'identité Collecta : inscription, connexion, JWT RS256, refresh tokens et publication JWKS. Il utilise PostgreSQL et ne doit jamais exposer ou versionner sa clé privée.

| Propriété | Valeur |
| --- | --- |
| Port | `8080` |
| Base | `auth_db` (PostgreSQL) |
| Configuration | `DB_URL`, `DB_USER`, `DB_PASSWORD`, `JWT_PRIVATE_KEY_LOCATION`, `JWT_PUBLIC_KEY_LOCATION` |
| OpenAPI | [`openapi.yaml`](openapi.yaml) |

## Endpoints

| Méthode | Endpoint | Description |
| --- | --- | --- |
| `POST` | `/api/v1/auth/register` | Créer un compte |
| `POST` | `/api/v1/auth/login` | Ouvrir une session |
| `POST` | `/api/v1/auth/refresh` | Renouveler le JWT |
| `POST` | `/api/v1/auth/logout` | Révoquer un refresh token |
| `GET` | `/.well-known/jwks.json` | Publier la clé publique |
| `GET` | `/actuator/health` | Santé du service |
| `GET` | `/actuator/prometheus` | Métriques |

## Développement et tests

Pour lancer la stack complète et ses dépendances, suivez le [guide Compose racine](../../README.md#démarrage-rapide). Pour compiler/tester ce service, depuis ce dossier :

```powershell
New-Item -ItemType Directory -Force src/test/resources/keys | Out-Null
openssl genpkey -algorithm RSA -out src/test/resources/keys/private.pem -pkeyopt rsa_keygen_bits:2048
openssl rsa -pubout -in src/test/resources/keys/private.pem -out src/test/resources/keys/public.pem
.\mvnw.cmd test
.\mvnw.cmd verify
```

Les clés de test sont générées localement comme dans la CI et ignorées par Git. Le rapport JaCoCo, s'il est généré, se trouve sous `target/site/jacoco/`. Un lancement autonome avec `.\mvnw.cmd spring-boot:run` requiert une base PostgreSQL configurée et une paire RSA de développement dans le chemin référencé par `JWT_PRIVATE_KEY_LOCATION` et `JWT_PUBLIC_KEY_LOCATION`. Ne réutilisez jamais ces clés en dehors d'un environnement local jetable.
