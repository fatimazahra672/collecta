#!/bin/sh
# Usage : sh deploy/scripts/k8s-up.sh [dev|staging]   (depuis la racine du dépôt)
set -e
ENV=${1:-dev}
minikube status >/dev/null 2>&1 || minikube start --cpus=4 --memory=6144 --cni=calico
minikube addons enable ingress
minikube addons enable metrics-server
for S in collection-service item-service; do
  minikube image build -t collecta/$S:dev services/$S
done
kubectl apply -k deploy/overlays/$ENV
kubectl -n collecta-$ENV rollout status statefulset/postgres --timeout=180s
kubectl -n collecta-$ENV rollout status deployment/collection-service --timeout=240s
kubectl -n collecta-$ENV rollout status deployment/item-service --timeout=240s
kubectl -n collecta-$ENV get pods
echo "Ajoute '$(minikube ip) collecta.local' au fichier hosts, puis : curl http://collecta.local/api/v1/collections (401 attendu sans token)"
