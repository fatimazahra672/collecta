# Sécurité

Collecta est un projet académique et une démonstration; il n'est pas annoncé comme un service de production. Les identifiants statiques de Docker Compose et les valeurs `dev-only-*` des overlays Kubernetes sont réservés aux environnements locaux/de démonstration. Ne les déployez pas sur un cluster public ou partagé.

## Signaler une vulnérabilité

Ne publiez pas de mot de passe, token, preuve de concept exploitable ou détail de vulnérabilité dans une issue ou une pull request publique.

Utilisez le mécanisme privé **Report a vulnerability** de GitHub sur le dépôt si celui-ci est activé. Si cette option n'est pas disponible, contactez en privé le responsable du dépôt via [son profil GitHub](https://github.com/fatimazahra672) et demandez un canal confidentiel. Merci d'inclure les composants et versions concernés, l'impact potentiel et les étapes de reproduction non destructives.

L'équipe accusera réception dès que possible, évaluera le signalement et coordonnera la correction et sa divulgation. N'incluez aucune donnée personnelle ou aucun secret réel dans le rapport.

## Mesures présentes dans le dépôt

- Les clés JWT de développement sont générées localement; elles ne doivent pas être versionnées.
- Les workflows incluent Gitleaks, Trivy et OWASP Dependency-Check.
- Les images Kubernetes s'exécutent avec des contraintes de sécurité et des NetworkPolicies sont définies.
- Les valeurs d'exemple ne constituent pas une configuration de production; utilisez une gestion dédiée des secrets, une rotation et des identifiants uniques pour tout environnement déployé.
