# Tests de charge k6

Script : `k6/load-test.js` — parcours utilisateur complet via le gateway (inscription, création d'une collection
et d'un item, lectures, nettoyage). Chaque utilisateur virtuel crée son propre compte `k6-…@example.test`.

## Seuils (le test échoue s'ils ne sont pas respectés)

| Mesure | Seuil |
|---|---|
| Le test a réellement envoyé des requêtes et terminé des itérations | > 0 |
| Vérifications (`checks`) réussies | > 99 % |
| Requêtes HTTP en erreur | < 1 % |
| Vérifications métier échouées (statuts inattendus) | < 1 % |
| Durée des appels API (p95) | < 500 ms |
| Durée inscription / connexion (p95, hachage du mot de passe) | < 1500 ms |

## Profils

| `PROFILE` | Charge | Usage |
|---|---|---|
| `smoke` | 1 utilisateur, ~45 s | vérifier que tout fonctionne |
| `load` (défaut) | jusqu'à 10 utilisateurs, ~3 min | charge normale |
| `hpa` | jusqu'à 30 utilisateurs, ~6 min | observer l'autoscaling |
| `stress` | jusqu'à 60 utilisateurs, ~5 min | trouver la limite |

## Lancer le test

Prérequis : la stack tourne et le gateway est exposé (`kubectl -n collecta-dev port-forward svc/gateway-service 8085:8085`).

Avec Docker (rien à installer ; depuis la racine du dépôt, Git Bash) :

```
docker run --rm -i -e BASE_URL=http://host.docker.internal:8085 -e PROFILE=smoke grafana/k6 run - < k6/load-test.js
docker run --rm -i -e BASE_URL=http://host.docker.internal:8085 -e PROFILE=load  grafana/k6 run - < k6/load-test.js
```

Avec k6 installé (`winget install k6`) : `k6 run -e PROFILE=load k6/load-test.js`.

## Observer l'autoscaling (profil `hpa`)

Dans deux autres terminaux, pendant le test :

```
kubectl -n collecta-dev get hpa -w
kubectl -n collecta-dev get pods -w
```

Le CPU de `gateway-service`, `collection-service` et `item-service` dépasse 70 % de la demande (200m) : le nombre de
réplicas passe de 1 à 2 puis 3, et redescend quelques minutes après la fin du test.

## Chauffe (démarrage à froid)

Avant la charge, `setup()` déroule un parcours complet avec un compte jetable. Ses requêtes portent le tag
`endpoint:warmup` : elles n'entrent pas dans les seuils, mais s'affichent dans le résumé (`{ endpoint:warmup }`).

Pourquoi : lors d'un premier test sur des services au repos, l'inscription a pris 13,7 s (contre 0,24 à 0,35 s une fois
les services « chauds »), à cause du chargement des classes Java et des connexions à la base. C'est une observation
réelle, à citer dans le rapport, mais elle ne doit pas masquer le comportement en régime normal.

## Remarques

- Le test supprime la collection et l'item de chaque itération, mais pas les comptes utilisateurs créés.
- Résultats à consigner dans le README : version testée (SHA), profil, nombre d'utilisateurs, p95, taux d'erreur, réplicas atteints.
