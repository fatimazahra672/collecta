# Collection Service

CRUD des collections, controle de propriete et partage public (`share_token`).

| Element | Valeur |
| --- | --- |
| Port | 8082 |
| Base | `collections_db` (PostgreSQL, migrations Flyway) |
| Securite | Resource Server : JWT RS256 valides avec le JWKS d'auth-service (`JWKS_URI`) |
| Java / Spring Boot | 21 / 4.0.9 |


## Configuration de la base (developpement local)

`application.yml` lit `DB_URL`, `DB_USER`, `DB_PASSWORD` (valeurs par defaut : PostgreSQL `localhost:5433`, utilisateur `collecta`).
Pour utiliser un autre PostgreSQL, creez un fichier **`src/main/resources/application-local.yml`** (ignore par Git, ne jamais le commiter) :

```yaml
spring:
  datasource:
    url: jdbc:postgresql://localhost:5432/collections_db
    username: votre_utilisateur
    password: votre_mot_de_passe
```

puis lancez avec le profil `local` :

```bash
./mvnw spring-boot:run -Dspring-boot.run.profiles=local
```

## Lancer en local
```bash
cd services/collection-service
./mvnw spring-boot:run -Dspring-boot.run.profiles=local
```
Verification : `http://localhost:8082/actuator/health` doit renvoyer `{"status":"UP"}`.

## Tests
```bash
./mvnw test      # tests unitaires (sans Docker)
./mvnw verify    # + tests d'integration Testcontainers (Docker requis) + couverture JaCoCo >= 70 %
```

## Regles importantes
- `owner_id` = `sub` du JWT. Une collection d'un autre utilisateur renvoie **404**.
- `POST /collections/{id}/share` genere un token de 256 bits (`SecureRandom`) ; le rappeler revoque l'ancien lien. `DELETE` coupe le partage.
- `GET /api/v1/public/collections/{token}` : sans JWT, sans donnee privee.