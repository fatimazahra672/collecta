# Collecta — Frontend

Application web Angular 18 pour gérer les collections, leurs éléments, le profil utilisateur, les statistiques et les imports CSV. Les routes privées sont protégées côté client et les requêtes vers les API passent par la gateway Collecta.

## Prérequis

- Node.js compatible avec Angular 18 (Node.js 18.19+ ou 20.11+ recommandé).
- npm, installé avec Node.js.
- Les services backend nécessaires pour les fonctions connectées; l'API gateway écoute sur `http://localhost:8085` dans Docker Compose.

## Installation et lancement

Depuis `frontend/` :

```powershell
npm ci
npm start
```

Le serveur de développement Angular est disponible sur <http://localhost:4200>. Le script `start` lance Angular CLI avec la configuration du workspace. Le frontend cible actuellement la gateway à l'adresse locale configurée dans le code; adaptez cette configuration pour un autre environnement.

## Build

```powershell
npm run build
```

Le build de production est écrit dans `dist/`.

## Structure

```text
src/
├── app/
│   ├── core/       # guards, interceptors et services partagés
│   ├── features/   # authentification, collections, profil, stats, imports
│   └── shared/     # composants réutilisables et shell de navigation
├── assets/         # ressources statiques, si présentes
├── index.html
├── main.ts
└── styles.css
public/             # fichiers servis tels quels
```

Les routes et fonctionnalités sont définies dans `src/app/`. Les services Angular du dossier `core/` et des features encapsulent les appels API.

## Conteneurisation

Le [`Dockerfile`](Dockerfile) et la configuration Nginx [`nginx.conf`](nginx.conf) construisent et servent l'application. Depuis la racine du dépôt, lancez la stack avec `docker compose --profile app up -d --build` après avoir créé les clés JWT décrites dans le [README racine](../README.md).

## Références

- [README racine](../README.md)
- [Angular CLI](https://angular.dev/tools/cli)
