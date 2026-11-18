# deploy/ : Kubernetes (Kustomize)

```
deploy/
  base/                 manifests communs (Postgres, collection-service, item-service, Ingress)
  overlays/dev/         namespace collecta-dev
  overlays/staging/     namespace collecta-staging
  scripts/k8s-up.sh     démarre Minikube, construit les images, déploie
```
Chaque Deployment : sondes startup/readiness/liveness sur `/actuator/health/*`, limites CPU/mémoire,
RollingUpdate (maxUnavailable 0, maxSurge 1), utilisateur non-root, FS en lecture seule, HPA (CPU 70 %, 1 à 3), PDB.
Services : ClusterIP. Annotations `prometheus.io/*` pour Prometheus.

## Démarrage
```
make k8s-up            # ou : sh deploy/scripts/k8s-up.sh dev
kubectl -n collecta-dev get pods
```
Ajouter `<minikube ip> collecta.local` au fichier hosts (Windows : C:\Windows\System32\drivers\etc\hosts, en administrateur).

## Mise à jour / rollback
```
kubectl -n collecta-dev rollout restart deployment/item-service
kubectl -n collecta-dev rollout undo deployment/item-service
```
## Pour les autres personnes
Ajouter son service = copier `base/item-service.yaml`, l'ajouter dans `base/kustomization.yaml`
(resources + configMapGenerator) et ses secrets dans chaque overlay. Les dossiers `monitoring/` et les
NetworkPolicy sont à ajouter à côté de `base/` sans modifier les fichiers des autres.
Les mots de passe des overlays sont des exemples de dev.
