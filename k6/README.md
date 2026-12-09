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

## Résultats — 28/11/2026 (profil `load`, 10 utilisateurs, 3 min)

Environnement : minikube sur un PC Windows (Docker Desktop), k6 lancé dans Docker sur la même machine, accès via
`kubectl port-forward` sur le gateway. Le SHA précis de l'image déployée n'a pas été conservé avec ces résultats; ce relevé historique n'est donc pas rattaché à une révision reproductible.

| Mesure | Résultat | Seuil |
|---|---|---|
| Parcours terminés / requêtes HTTP | 468 / 4232 (~23 requêtes/s) | |
| Vérifications (`checks`) | 3294 sur 3294 (100 %) | > 99 % |
| Requêtes en erreur | 0 sur 4232 | < 1 % |
| API, p95 (médiane 20 ms) | 94 ms | < 500 ms |
| Inscription / connexion, p95 (10 inscriptions) | 312 ms | < 1500 ms |
| Appel le plus lent | 674 ms | |

Un test préalable de 45 s (`smoke`, 1 utilisateur, 18 parcours) donne les mêmes ordres de grandeur : API p95 56 ms,
inscription p95 221 ms, 0 erreur.

### Démarrage à froid
Sur des services au repos, la toute première inscription a pris 13,7 s (contre 0,24 à 0,35 s ensuite) : chargement des
classes Java et ouverture des connexions à la base. C'est pourquoi `setup()` fait une phase de chauffe tagguée
`endpoint:warmup`, exclue des seuils mais visible dans le résumé.

### Autoscaling observé (`kubectl describe hpa`)
Pendant le test, `gateway-service`, `collection-service` et `item-service` sont passés de 1 à 2 réplicas
(`SuccessfulRescale … cpu resource utilization above target`), puis sont revenus à 1 environ 5 minutes après la fin de la
charge (`All metrics below target`). Maximum atteint : 2 réplicas sur 3 autorisés.

Un instantané `kubectl top pods` juste après le test montre `collection-service` comme point chaud (un pod à 314m de CPU,
soit 157 % de sa demande de 200m, pour moins de 12m sur la plupart des autres pods), avec une charge inégale entre ses deux
réplicas. Hypothèses, non vérifiées : `item-service` appelle `collection-service` à chaque opération, et les connexions
HTTP persistantes du gateway restent attachées au pod d'origine.

Au redémarrage de minikube, les trois HPA sont aussi montés à 3 réplicas sans charge utilisateur : ils ont vraisemblablement
réagi au pic de CPU du démarrage des JVM pendant que metrics-server n'était pas encore disponible.

### Limites de la mesure
- k6, minikube et le port-forward partagent la même machine : les latences incluent ces frais.
- Les utilisateurs font une pause de 2 s par parcours : 10 utilisateurs produisent ~23 requêtes/s. Le test montre une
  marge confortable, il ne cherche pas la limite du système (profil `stress`).
- Un seul test `load` a été réalisé ; les chiffres ne sont pas une moyenne sur plusieurs exécutions.

## Remarques

- Le test supprime la collection et l'item de chaque itération, mais pas les comptes utilisateurs créés.
- Résultats à consigner dans le README : version testée (SHA), profil, nombre d'utilisateurs, p95, taux d'erreur, réplicas atteints.
