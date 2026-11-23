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