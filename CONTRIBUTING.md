# Contribuer à Collecta

Merci de contribuer. Pour les changements importants, ouvrez d'abord une issue afin de discuter du besoin et de son périmètre.

## Proposer un changement

1. Forkez le dépôt et créez une branche depuis `main`, par exemple `feature/import-csv` ou `fix/gateway-timeout`.
2. Gardez les modifications ciblées et ajoutez ou adaptez les tests correspondant au comportement changé.
3. Lancez les vérifications adaptées avant de pousser :
   - Backend : depuis le dossier concerné, `.\mvnw.cmd verify` (PowerShell) ou `./mvnw verify` (macOS/Linux).
   - Frontend : depuis `frontend/`, `npm ci`, puis `npm run build`.
   - Kubernetes : validez le rendu Kustomize avec `kubectl kustomize deploy/overlays/dev`.
4. Ouvrez une pull request vers `main`. Décrivez le problème, la solution, les vérifications lancées et les impacts sur la configuration ou les manifests. Ajoutez des captures expurgées si l'interface change.

Ne commitez jamais de clés privées, tokens, mots de passe réels, fichiers `.env` locaux, données personnelles ou résultats de tests contenant des informations sensibles. Utilisez des valeurs factices clairement réservées au développement et les Secrets GitHub/Kubernetes pour les environnements appropriés.

## Conventions

- Messages de commit concis, à l'impératif, avec un préfixe lorsque cela aide à catégoriser : `feat:`, `fix:`, `docs:`, `test:`, `build:` ou `ci:`.
- Préservez les conventions et le formatage du composant modifié; évitez les changements sans rapport avec la demande.
- Documentez toute nouvelle variable de configuration et tout nouveau endpoint dans le README du composant et, si pertinent, son contrat OpenAPI.
- Une pull request doit passer les contrôles CI applicables. Expliquez explicitement tout contrôle impossible à lancer localement.

## Signalement de vulnérabilité

Pour une vulnérabilité, ne créez pas d'issue publique. Suivez les instructions de [SECURITY.md](SECURITY.md).
