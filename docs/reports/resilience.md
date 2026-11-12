# Rapport de résilience — Collecta

**Équipe :** El Hamdani Fatima Zohra · Aya Bouibauan · Rachida Amourak
**Date :** 12/11/2026

## 1. Tests de disponibilité

| ID | Scénario | Résultat attendu | Résultat obtenu | Statut |
| :--- | :--- | :--- | :--- | :--- |
| D-1 | Déployer une nouvelle version pendant un test de charge | 0 erreur 5xx | (à faire sur Minikube) | ⏳ |
| D-2 | Bloquer l'endpoint de santé d'un pod | Pod retiré du trafic | (à faire sur Minikube) | ⏳ |
| D-3 | Mesurer la disponibilité sur 24h | ≥ 99% | (à faire) | ⏳ |
| D-4 | Charge à 100 utilisateurs | HPA passe à 2+ réplicas | (à faire sur Minikube) | ⏳ |

## 2. Tests de sécurité

| ID | Scénario | Commande | Résultat attendu | Résultat obtenu | Statut |
| :--- | :--- | :--- | :--- | :--- | :--- |
| S-1 | Appeler l'API sans JWT | `curl http://localhost:8085/api/v1/stats/overview` | 401 Unauthorized | 401 Unauthorized | ✅ |
| S-2 | Appeler l'API avec JWT expiré | `curl ... -H "Authorization: Bearer <token_expiré>"` | 401 Unauthorized | 401 (Jwt expired at ...) | ✅ |
| S-3 | Appeler l'API avec JWT valide | `curl ... -H "Authorization: Bearer <token>"` | 200 OK | 200 OK | ✅ |
| S-4 | Scan OWASP ZAP baseline | (à faire) | 0 alerte HIGH | (à faire) | ⏳ |
| S-5 | Appeler un service interne depuis l'extérieur | `curl http://localhost:8084/api/v1/stats/overview` | Connexion refusée | (à faire) | ⏳ |
| S-6 | Scan Trivy des images | `trivy image collecta/gateway-service` | 0 CRITICAL | (à faire) | ⏳ |

## 3. Tests de résilience

| ID | Scénario | Commande | Résultat attendu | Résultat obtenu | Statut |
| :--- | :--- | :--- | :--- | :--- | :--- |
| R-1 | Supprimer un pod | `kubectl delete pod <pod>` | Pod recréé en < 30s | (à faire sur Minikube) | ⏳ |
| R-2 | Arrêter l'Insights-service | `docker stop collecta-insights-1` | Gateway renvoie 503 | (à faire) | ⏳ |
| R-3 | Injecter 2s de latence | (Toxiproxy) | Timeouts bornés | (à faire) | ⏳ |
| R-4 | Redémarrer PostgreSQL | `docker restart collecta-postgres-insights-1` | Services se reconnectent en < 60s | (à faire) | ⏳ |
| R-5 | Pic de trafic sur la Gateway | (k6) | Rate limiting actif | (à faire) | ⏳ |
| R-6 | Déployer une image défectueuse | (à faire) | Retour arrière automatique | (à faire) | ⏳ |

## 4. Conclusion

Les tests de sécurité S-1, S-2 et S-3 sont validés avec succès. Les tests de disponibilité et de résilience (D-*, R-*) nécessitent un environnement Kubernetes (Minikube) qui n'est pas encore configuré. Ils seront réalisés dès que l'infrastructure sera prête.

## 5. Captures d'écran

- `docs/reports/captures/S-1-401.png` : Appel sans token
- `docs/reports/captures/S-2-401-expired.png` : Appel avec token expiré
- `docs/reports/captures/S-3-200.png` : Appel avec token valide