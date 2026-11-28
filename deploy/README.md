# deploy/ : Kubernetes (Kustomize)

```
deploy/
  base/                 manifests communs (tous les services, PostgreSQL, MinIO, Ingress)
  overlays/dev/         namespace collecta-dev
  overlays/staging/     namespace collecta-staging
  overlays/ci/          dev + requests CPU réduites (runners GitHub à 2 CPU)
  scripts/k8s-up.sh     démarre Minikube, construit les images, déploie
  scripts/deploy.sh     déploie un tag d'image et fait le rollback automatique en cas d'échec
```

## Services déployés

| Type | Éléments |
| --- | --- |
| Microservices (Deployment + Service ClusterIP + HPA + PDB) | `auth-service` (8080), `user-service` (8081), `collection-service` (8082), `item-service` (8083), `insights-service` (8084), `gateway-service` (8085), `media-service` (8088) |
| Frontend | `frontend` (nginx, port 80) |
| Données (StatefulSet + PVC) | une base PostgreSQL par service, `minio` (9000 / console 9001) |
| Entrée | Ingress `collecta.local` vers le gateway et le frontend |

Chaque Deployment : sondes startup/readiness/liveness sur `/actuator/health/*`, limites CPU/mémoire,
RollingUpdate (maxUnavailable 0, maxSurge 1), utilisateur non-root, FS en lecture seule, HPA (CPU 70 %, 1 à 3), PDB.
Annotations `prometheus.io/*` pour Prometheus.

## Prérequis : Secret `auth-keys`

Les clés JWT (RS256) ne sont **ni dans l'image ni dans le dépôt**. `auth-service` les lit dans un Secret
monté sur `/etc/collecta/keys` : sans ce Secret, le pod ne démarre pas.

```bash
mkdir -p ~/collecta-dev-keys && cd ~/collecta-dev-keys
openssl genpkey -algorithm RSA -pkeyopt rsa_keygen_bits:2048 -out private.pem
openssl pkey -in private.pem -pubout -out public.pem

kubectl create namespace collecta-dev --dry-run=client -o yaml | kubectl apply -f -
kubectl -n collecta-dev create secret generic auth-keys \
  --from-file=private.pem --from-file=public.pem
```

À faire une fois par namespace (`collecta-staging` : mêmes commandes avec d'autres clés). Ne jamais committer ces fichiers.

## Démarrage

```bash
make k8s-up            # ou : sh deploy/scripts/k8s-up.sh dev
kubectl -n collecta-dev get pods
```

Accès depuis le poste (Windows : `minikube tunnel` est peu fiable, préférer `port-forward`) :

```bash
kubectl -n collecta-dev port-forward svc/gateway-service 8085:8085   # API
kubectl -n collecta-dev port-forward svc/frontend 4200:80            # interface
kubectl -n collecta-dev port-forward svc/minio 9000:9000             # images (URLs présignées)
```

Ou via l'Ingress : ajouter `<minikube ip> collecta.local` au fichier hosts
(Windows : `C:\Windows\System32\drivers\etc\hosts`, en administrateur).

> `k8s-up.sh` ne reconstruit pas une image déjà présente dans Minikube (le tag `dev` ne change pas).
> Après une modification du code : `REBUILD="item-service" sh deploy/scripts/k8s-up.sh dev`
> puis `kubectl -n collecta-dev rollout restart deployment/item-service`.

## Déploiement, CI/CD et rollback

### Script `deploy.sh`

```bash
sh deploy/scripts/deploy.sh <dev|staging|ci> <tag> [timeout]
```

Applique l'overlay choisi avec le tag d'image demandé pour tous les services, attend la fin de chaque
`rollout`, puis **annule (`rollout undo`) uniquement les Deployments dont la révision a changé** si un
rollout échoue ; le script se termine alors en erreur (code 1). `NAMESPACE=...` permet de forcer le namespace.

### Workflow `.github/workflows/deploy.yml`

| Job | Rôle |
| --- | --- |
| `manifests` | `kustomize build` + validation `kubeconform` (Kubernetes 1.30) pour `dev`, `staging` et `ci` |
| `deploy-kind` | cluster kind éphémère, déploiement avec `deploy.sh`, smoke test (readiness 200, `/api/v1/collections` répond 401 sans token), puis **test de rollback** avec un tag inexistant (`tag-inexistant`) : le déploiement doit échouer et la version saine doit être restaurée |

Le déclenchement manuel (`workflow_dispatch`) n'est disponible que si le workflow existe sur la branche par défaut.
Le déploiement vers un vrai cluster de staging (kubeconfig en secret GitHub) reste à faire.

## Mise à jour / rollback manuels

```bash
kubectl -n collecta-dev rollout restart deployment/item-service
kubectl -n collecta-dev rollout undo deployment/item-service
kubectl -n collecta-dev rollout history deployment/item-service
```

## Tests de charge

Les tests k6 (smoke, load, hpa, stress), leurs seuils et les résultats mesurés sont dans [`k6/README.md`](../k6/README.md).

## Pour les autres personnes

Ajouter son service = copier `base/item-service.yaml`, l'ajouter dans `base/kustomization.yaml`
(resources + configMapGenerator) et ses secrets dans chaque overlay, puis ajouter son nom dans `SERVICES` de
`scripts/deploy.sh`. Les dossiers `monitoring/` et les NetworkPolicy sont à ajouter à côté de `base/`
sans modifier les fichiers des autres.
Les mots de passe des overlays sont des exemples de dev.

## Tests de validation (Minikube, namespace collecta-dev)

### Rolling update sans coupure
`kubectl -n collecta-dev rollout restart deployment/item-service`
Un nouveau pod est créé (`Init`, puis `Running 0/1`) et devient `1/1` après ~70 s (démarrage de Spring) ;
l'ancien pod n'est arrêté (`Terminating`) qu'après. `maxUnavailable: 0` garantit qu'il reste toujours un pod prêt.

### Mise à jour cassée et rollback
`kubectl -n collecta-dev set image deployment/item-service item-service=collecta/item-service:does-not-exist`
Le nouveau pod reste en `ErrImagePull` / `ImagePullBackOff`, l'ancien pod continue de servir (`1/1 Running`) : aucune interruption.
`kubectl -n collecta-dev rollout undo deployment/item-service` rétablit la version saine (`successfully rolled out`) ;
`rollout history` montre la révision restaurée.

### Autoscaling (HPA, CPU 70 %, 1 à 3 pods)
Charge générée par un pod qui appelle `http://item-service:8083/actuator/health` en boucle :
- repos : `cpu: 2%/70%`, 1 pod ;
- sous charge : `cpu: 203%/70%`, passage à 3 pods (les nouveaux pods sont `Ready` après ~80 s) ;
- charge arrêtée : retour à 1 pod après quelques minutes (stabilisation du HPA).
Le HPA se déclenche aussi au démarrage des pods (pic de CPU de Spring) puis redescend à 1.
Résultats sous charge applicative (k6) : voir `k6/README.md`.
