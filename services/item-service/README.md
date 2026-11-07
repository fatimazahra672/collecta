# Item Service

CRUD des elements (metadonnees JSONB), tags many-to-many, recherche full-text + trigram.

| Element | Valeur |
| --- | --- |
| Port | 8083 |
| Base | `items_db` (PostgreSQL 16 : JSONB, tsvector, extension `pg_trgm`) |
| Appel sortant | `collection-service` (`COLLECTION_SERVICE_URL`) : timeout 2 s, 1 retry, circuit breaker (Resilience4j) |
| Securite | Resource Server (JWT RS256 via JWKS d'auth-service) |


## Configuration de la base (developpement local)

`application.yml` lit `DB_URL`, `DB_USER`, `DB_PASSWORD` (valeurs par defaut : PostgreSQL `localhost:5433`, utilisateur `collecta`).
Pour utiliser un autre PostgreSQL, creez un fichier **`src/main/resources/application-local.yml`** (ignore par Git, ne jamais le commiter) :

```yaml
spring:
  datasource:
    url: jdbc:postgresql://localhost:5432/items_db
    username: votre_utilisateur
    password: votre_mot_de_passe
```

puis lancez avec le profil `local` :

```bash
./mvnw spring-boot:run -Dspring-boot.run.profiles=local
```

L'extension `pg_trgm` doit etre disponible : `CREATE EXTENSION IF NOT EXISTS pg_trgm;` (a executer une fois dans `items_db` si l'utilisateur n'a pas le droit de la creer).

## Lancer en local
```bash
cd services/item-service
./mvnw spring-boot:run -Dspring-boot.run.profiles=local
```
Verification : `http://localhost:8083/actuator/health` doit renvoyer `{"status":"UP"}`.

## Tests
```bash
./mvnw test      # unitaires + resilience (sans Docker)
./mvnw verify    # + integration Testcontainers (Docker requis) + JaCoCo >= 70 %
```

## Regles importantes
- Lecture : filtre sur `owner_id` (colonne dupliquee), **aucun appel inter-service** -> continue de marcher si collection-service est en panne.
- Ecriture (`POST .../items`) : verifie la propriete de la collection ; **404** si pas a lui, **503** si collection-service est indisponible.
- Recherche : `?q=Nueromancien` trouve `Neuromancien` (pg_trgm). Tri : `sort=title|rating|relevance|created`.