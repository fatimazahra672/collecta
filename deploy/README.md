# Déployer Collecta sur Kubernetes

Les manifests utilisent Kustomize : `base/` contient les ressources communes et `overlays/` les variantes d'environnement. Le déploiement local vise Minikube; le workflow CI utilise kind.

## Prérequis

- Docker, `kubectl`, Kustomize (inclus dans `kubectl`) et Minikube.
- Pour le script automatisé : environnement shell POSIX (`sh`), `make` en option.
- Au moins 4 CPU et environ 6 Go de mémoire disponibles pour Minikube.

## Overlays

| Overlay | Namespace | Usage |
| --- | --- | --- |
| `dev` | `collecta-dev` | Développement local; images `:dev`, ressources et secrets de démonstration |
| `staging` | `collecta-staging` | Modèle d'environnement de staging; les valeurs `CHANGE_ME_*` doivent être remplacées avant application |
| `ci` | `collecta-dev` | Profil allégé utilisé par le workflow kind |

Les mots de passe des overlays `dev` et `ci` sont factices et réservés aux clusters locaux/éphémères. Les secrets Kubernetes encodés en base64 ne sont pas un coffre-fort. Ne déployez pas les overlays fournis en production; utilisez un gestionnaire de secrets et une configuration sécurisée adaptée à l'environnement.

## Minikube

### 1. Démarrer Minikube et activer les addons

Le script de déploiement démarre Minikube s'il est arrêté, mais le namespace et le Secret doivent exister avant l'application des manifests. Démarrez d'abord le cluster :

```powershell
minikube start --cpus=4 --memory=6144 --cni=calico
minikube addons enable ingress
minikube addons enable metrics-server
```

### 2. Créer les clés JWT et le Secret Kubernetes

`auth-service` exige un Secret `auth-keys` contenant une paire RSA, générée localement et jamais commise :

```powershell
New-Item -ItemType Directory -Force .jwt-keys | Out-Null
openssl genpkey -algorithm RSA -out .jwt-keys/private.pem -pkeyopt rsa_keygen_bits:2048
openssl rsa -pubout -in .jwt-keys/private.pem -out .jwt-keys/public.pem
kubectl create namespace collecta-dev
kubectl -n collecta-dev create secret generic auth-keys --from-file=private.pem=.jwt-keys/private.pem --from-file=public.pem=.jwt-keys/public.pem
```

Cette étape est à effectuer une seule fois par namespace/cluster. Pour un namespace déjà créé, ne relancez pas `kubectl create namespace`; recréez le Secret avec une procédure de rotation adaptée.

### 3. Construire et déployer

Le script `k8s-up.sh` démarre Minikube si besoin, active Ingress et metrics-server, construit/charge les images puis applique l'overlay :

```powershell
sh deploy/scripts/k8s-up.sh dev
kubectl -n collecta-dev get pods
```

Pour appliquer explicitement les manifests (les images `collecta/*:dev` doivent déjà être accessibles au cluster) :

```powershell
kubectl apply -k deploy/overlays/dev
kubectl -n collecta-dev get deployments,services
```

Le rendu sans application :

```powershell
kubectl kustomize deploy/overlays/dev
```

`make k8s-up` et `make k8s-render` sont également disponibles si `make` est installé.

## Accéder à l'application via Ingress

L'Ingress attend l'hôte `collecta.local`. Ouvrez un tunnel vers le contrôleur :

```powershell
kubectl -n ingress-nginx port-forward svc/ingress-nginx-controller 8080:80
```

Depuis un autre terminal, validez l'API en fournissant l'hôte attendu :

```powershell
curl.exe -i -H "Host: collecta.local" http://localhost:8080/api/v1/collections
```

Sans JWT, une réponse `401` est attendue. Pour l'accès navigateur, ajoutez `127.0.0.1 collecta.local` au fichier hosts de la machine, puis ouvrez <http://collecta.local:8080>. Le frontend livré par cet overlay utilise actuellement une URL API locale; si le navigateur n'atteint pas la gateway par `localhost:8085`, ouvrez aussi un port-forward :

```powershell
kubectl -n collecta-dev port-forward svc/gateway-service 8085:8085
```

## Monitoring Kubernetes

Depuis la racine du dépôt :

```powershell
kubectl apply -k deploy/monitoring
kubectl -n monitoring get pods
```

Voir [monitoring/README.md](../monitoring/README.md) pour Prometheus, Grafana et les dashboards.

## Mise à jour et rollback

```powershell
kubectl -n collecta-dev rollout status deployment/item-service
kubectl -n collecta-dev rollout restart deployment/item-service
kubectl -n collecta-dev rollout undo deployment/item-service
```

Pour reconstruire explicitement les images locales, utilisez `REBUILD=all sh deploy/scripts/k8s-up.sh dev` depuis un shell POSIX.

## CI/CD

Le workflow [`.github/workflows/deploy.yml`](../.github/workflows/deploy.yml) valide les overlays et déploie sur un cluster kind éphémère. Le déploiement utilise des tags dérivés du commit, vérifie l'état de l'application et inclut un test de rollback. Ce pipeline ne constitue pas un déploiement sur un cluster de production.

## Structure

```text
deploy/
├── base/              # ressources communes des services et dépendances
├── monitoring/        # stack d'observabilité sur Kubernetes
├── networkpolicies/   # règles réseau inter-pods
├── overlays/
│   ├── ci/
│   ├── dev/
│   └── staging/
└── scripts/           # déploiement Minikube et CI
```
