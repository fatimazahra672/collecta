# Déploiement Kubernetes (Kustomize)

Manifests de déploiement de Collecta : `base/` (commun) + `overlays/` (dev, staging, ci). Cible : Minikube pour le développement, kind pour la CI.

## Structure

```text
deploy/
├── base/                 # manifests communs
│   ├── postgres.yaml     # StatefulSet PostgreSQL 16 (PVC), max_connections=200
│   ├── minio.yaml        # StatefulSet MinIO
│   ├── auth-service.yaml, user-service.yaml, collection-service.yaml,
│   │   item-service.yaml, media-service.yaml, insights-service.yaml,
│   │   gateway-service.yaml, frontend.yaml
│   ├── ingress.yaml      # collecta.local : / → frontend, /api et /.well-known → gateway
│   ├── init-databases.sh # crée les rôles et bases au 1er démarrage du volume
│   └── kustomization.yaml
├── overlays/
│   ├── dev/              # namespace collecta-dev
│   ├── staging/          # namespace collecta-staging
│   └── ci/               # dev allégé (requests CPU 50m) pour le runner GitHub de 2 CPU
└── scripts/
    ├── k8s-up.sh         # démarre Minikube, construit les images, applique l'overlay
    └── deploy.sh         # déploiement CI : images taguées SHA + rollback automatique
```

## Services et ports

| Composant | Port | Remarque |
| --- | --- | --- |
| auth-service | 8080 | émet les JWT (RS256), expose le JWKS |
| user-service | 8081 | |
| collection-service | 8082 | HPA + PDB |
| item-service | 8083 | HPA + PDB |
| insights-service | 8084 | |
| gateway-service | 8085 | point d'entrée de l'API, HPA + PDB |
| media-service | 8088 | |
| frontend | 80 | nginx |
| MinIO | 9000 / 9001 | |
| PostgreSQL | 5432 | un StatefulSet, une base par service |

Tous les Deployments ont des sondes startup / readiness / liveness (`/actuator/health/*`), `RollingUpdate` (`maxUnavailable: 0`, `maxSurge: 1`), `runAsNonRoot` (10001), système de fichiers en lecture seule (+ `emptyDir` sur `/tmp`) et un initContainer qui attend PostgreSQL. L'**HPA** (CPU 70 %, 1 à 3 pods) et le **PDB** ne sont définis que pour `collection-service`, `item-service` et `gateway-service`.

## Prérequis : Secret des clés JWT

`auth-service` lit ses clés RSA depuis un Secret `auth-keys` monté dans `/etc/collecta/keys` (variables `JWT_PRIVATE_KEY_LOCATION` et `JWT_PUBLIC_KEY_LOCATION`). Les clés ne sont **jamais** dans le dépôt ni dans l'image. À créer une fois par cluster, **après** le namespace :

```bash
kubectl create namespace collecta-dev
kubectl -n collecta-dev create secret generic auth-keys \
  --from-file=private.pem=$HOME/collecta-dev-keys/private.pem \
  --from-file=public.pem=$HOME/collecta-dev-keys/public.pem
```

Sans ce Secret, `auth-service` reste en `ContainerCreating` / `CrashLoopBackOff` et tous les services qui valident les JWT échouent.

## Démarrage (Minikube)

```bash
make k8s-up                     # ou : sh deploy/scripts/k8s-up.sh dev
kubectl -n collecta-dev get pods
```

Le script démarre Minikube (`--cpus=4 --memory=6144 --cni=calico`), active `ingress` et `metrics-server`, construit les images une par une dans Minikube (`REBUILD=1` pour forcer la reconstruction) puis applique `deploy/overlays/dev`.

Le frontend appelle `http://localhost:8085/api/v1` : il faut donc ouvrir trois port-forwards.

```bash
kubectl -n collecta-dev port-forward svc/gateway-service 8085:8085
kubectl -n collecta-dev port-forward svc/frontend 4200:80
kubectl -n collecta-dev port-forward svc/minio 9000:9000
```

Accès par l'Ingress :

```bash
kubectl -n ingress-nginx port-forward svc/ingress-nginx-controller 8080:80
curl -i -H "Host: collecta.local" http://localhost:8080/api/v1/collections   # 401 sans token
```

## Mise à jour et retour arrière

```bash
kubectl -n collecta-dev rollout restart deployment/item-service
kubectl -n collecta-dev rollout status  deployment/item-service
kubectl -n collecta-dev rollout undo    deployment/item-service
```

Si les images ont changé mais que les pods gardent l'ancienne version : `REBUILD=1 sh deploy/scripts/k8s-up.sh dev` puis `rollout restart`.

## CI/CD et rollback automatique

Le workflow `.github/workflows/deploy.yml` comporte deux jobs :

1. **manifests** : `kubectl kustomize` + `kubeconform` sur `dev`, `staging` et `ci` (à chaque PR).
2. **deploy-kind** (push sur `main`) : construit les 8 images taguées avec le SHA du commit, crée un cluster kind, charge les images, crée le namespace et le Secret `auth-keys` (clés générées à la volée), exécute `deploy.sh ci $TAG`, puis un smoke test (readiness 200, `GET /api/v1/collections` sans token → 401) et un test de rollback avec un tag inexistant.

`deploy/scripts/deploy.sh <overlay> <tag> [timeout]` applique l'overlay avec le tag demandé, attend `rollout status` et, en cas d'échec, annule (`rollout undo`) uniquement les Deployments dont la révision a changé. La variable `NAMESPACE` permet de surcharger le namespace. L'overlay `ci` réduit les requests CPU à 50 m car le runner n'a que 2 CPU.

## Tests de charge

Les tests k6 (profils smoke / load / hpa / stress) et leurs résultats sont décrits dans [`k6/README.md`](../k6/README.md).

## Pour les autres personnes

- **Ajouter un service** : copier un manifest de `base/` (Deployment + Service), l'ajouter à `base/kustomization.yaml`, ajouter la base dans `init-databases.sh` et, si besoin, une route dans l'Ingress.
- **Bases de données** : `init-databases.sh` ne s'exécute qu'à la première création du volume. Sur Minikube le volume hostpath est réutilisé : si un rôle ou une base manque, les créer à la main avec `psql` (ou `minikube delete` pour repartir de zéro).
- **Mots de passe** : ceux des overlays sont des exemples de développement ; ne jamais y mettre de secret réel.
- **Monitoring / NetworkPolicies** : voir les sections correspondantes ajoutées par la Personne C (`deploy/monitoring/`, `deploy/networkpolicies/`).

## Tests de validation (Minikube, namespace collecta-dev)

### Rolling update sans coupure

```bash
kubectl -n collecta-dev rollout restart deployment/item-service
kubectl -n collecta-dev rollout status  deployment/item-service
```

Pendant le rolling update, une boucle de requêtes sur l'API ne reçoit aucune erreur (`maxUnavailable: 0`).

### Image cassée puis rollback

```bash
kubectl -n collecta-dev set image deployment/item-service item-service=collecta/item-service:inexistante
kubectl -n collecta-dev rollout status deployment/item-service --timeout=60s   # échec
kubectl -n collecta-dev rollout undo deployment/item-service
```

Les anciens pods restent en service pendant l'échec, puis la version précédente est restaurée.

### HPA sous charge

```bash
kubectl -n collecta-dev get hpa -w
docker run --rm -e BASE_URL=http://host.docker.internal:8085 grafana/k6 run - < k6/load-test.js
```

Sous charge, `gateway-service`, `collection-service` et `item-service` passent de 1 à 2 pods puis redescendent à 1 après environ 5 minutes.

## Plan de repli Docker Compose

Si Minikube ou Kubernetes n'est pas disponible (par exemple sur une machine sans Docker Desktop, ou en cas de problème d'infrastructure), l'application peut être lancée entièrement via Docker Compose. C'est le "plan B" prévu dans le cahier des charges.

**Prérequis** : les clés JWT doivent être générées dans un dossier local (`.jwt-keys/`), ignoré par Git.

**Démarrage complet de la stack :**
```bash
docker compose --profile app up -d --build