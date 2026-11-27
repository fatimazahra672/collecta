#!/bin/sh
# Usage : sh deploy/scripts/k8s-up.sh [dev|staging]     (depuis la racine du dépôt)
# Images : construites une par une avec Docker puis chargées dans Minikube (cache nettoyé entre chaque
# build pour économiser le disque). Une image déjà présente dans Minikube n'est pas reconstruite.
#   REBUILD="item-service auth-service" sh deploy/scripts/k8s-up.sh   -> reconstruit ces images
#   REBUILD=all sh deploy/scripts/k8s-up.sh                          -> reconstruit tout
set -e
ENV=${1:-dev}
minikube status >/dev/null 2>&1 || minikube start --cpus=4 --memory=6144 --cni=calico
minikube addons enable ingress
minikube addons enable metrics-server

build_image() {
  name=$1; ctx=$2
  if [ "$REBUILD" != "all" ] && ! echo " $REBUILD " | grep -q " $name " \
     && minikube image ls | grep -q "collecta/$name:dev"; then
    echo "== image $name déjà présente (REBUILD=$name pour la reconstruire)"; return
  fi
  echo "== build $name"
  docker build -t collecta/$name:dev "$ctx"
  minikube image load collecta/$name:dev
  docker rmi collecta/$name:dev >/dev/null 2>&1 || true
  docker builder prune -f >/dev/null 2>&1 || true
}

for S in collection-service item-service auth-service user-service media-service insights-service gateway-service; do
  build_image $S services/$S
done
build_image frontend frontend

kubectl apply -k deploy/overlays/$ENV
kubectl -n collecta-$ENV rollout status statefulset/postgres --timeout=240s
kubectl -n collecta-$ENV rollout status statefulset/minio --timeout=240s
for D in auth-service user-service collection-service item-service media-service insights-service gateway-service frontend; do
  kubectl -n collecta-$ENV rollout status deployment/$D --timeout=420s
done
kubectl -n collecta-$ENV get pods
echo "Accès : kubectl -n ingress-nginx port-forward svc/ingress-nginx-controller 8080:80  puis http://localhost:8080 (Host: collecta.local)"
