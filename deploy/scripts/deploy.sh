#!/bin/sh
# Déploie une version (tag d'image) d'un overlay Kustomize, attend la fin des rollouts et,
# si l'un d'eux échoue, revient automatiquement à la version précédente.
#
# Usage (depuis la racine du dépôt) :
#   sh deploy/scripts/deploy.sh <dev|staging|ci> <tag-image> [timeout-par-rollout-en-secondes]
# Le namespace est collecta-<overlay> ; NAMESPACE=... le remplace (l'overlay ci déploie dans collecta-dev).
# Exemple en CI : sh deploy/scripts/deploy.sh dev "$GITHUB_SHA" 420
#
# Prérequis : kubectl pointe sur le bon cluster, le Secret auth-keys existe dans le namespace.
# Code de sortie : 0 = déployé ; 1 = échec (retour arrière tenté) ; 2 = mauvais arguments.
set -u

ENV=${1:?usage: deploy.sh <dev|staging|ci> <tag-image> [timeout]}
TAG=${2:?usage: deploy.sh <dev|staging|ci> <tag-image> [timeout]}
TIMEOUT=${3:-420}
ROLLBACK_TIMEOUT=${ROLLBACK_TIMEOUT:-180}
NS="${NAMESPACE:-collecta-$ENV}"
DEPLOY_DIR=$(cd "$(dirname "$0")/.." && pwd)
SERVICES="auth-service user-service collection-service item-service media-service insights-service gateway-service frontend"
STATEFULSETS="postgres minio"

if [ ! -d "$DEPLOY_DIR/overlays/$ENV" ]; then
  echo "ERREUR : overlay inconnu '$ENV' (attendu : dev, staging ou ci)" >&2
  exit 2
fi

# Overlay temporaire posé au-dessus de l'overlay choisi : il ne fait que remplacer les tags d'images.
TMP="$DEPLOY_DIR/overlays/_deploy-$$"
cleanup() { rm -rf "$TMP"; }
trap cleanup EXIT
trap 'exit 1' INT TERM
mkdir -p "$TMP"
{
  echo "apiVersion: kustomize.config.k8s.io/v1beta1"
  echo "kind: Kustomization"
  echo "resources:"
  echo "  - ../$ENV"
  echo "images:"
  for S in $SERVICES; do
    echo "  - name: collecta/$S"
    echo "    newTag: \"$TAG\""
  done
} > "$TMP/kustomization.yaml"

revision() {
  kubectl -n "$NS" get deployment "$1" \
    -o 'jsonpath={.metadata.annotations.deployment\.kubernetes\.io/revision}' 2>/dev/null || true
}

diagnostics() {
  echo "---- état du namespace $NS ----"
  kubectl -n "$NS" get pods -o wide || true
  echo "---- derniers événements ----"
  kubectl -n "$NS" get events --sort-by=.lastTimestamp 2>/dev/null | tail -25 || true
}

# On ne restaure que les déploiements dont la révision a changé pendant CE déploiement :
# un service inchangé ne doit pas être renvoyé vers une version plus ancienne.
rollback() {
  echo "== Retour arrière vers la version précédente"
  for S in $SERVICES; do
    before=$(cat "$TMP/before-$S" 2>/dev/null || true)
    after=$(revision "$S")
    if [ "$before" = "$after" ]; then
      echo "  $S : inchangé, rien à restaurer"
    elif kubectl -n "$NS" rollout undo deployment/"$S" >/dev/null 2>&1; then
      echo "  $S : restauré (révision $before)"
      kubectl -n "$NS" rollout status deployment/"$S" --timeout="${ROLLBACK_TIMEOUT}s" || true
    else
      echo "  $S : aucune version précédente (premier déploiement ?)"
    fi
  done
}

fail() {
  echo "ERREUR : $1" >&2
  diagnostics
  rollback
  echo "ÉCHEC du déploiement de $TAG (retour arrière effectué)." >&2
  exit 1
}

echo "== Déploiement de la version '$TAG' dans $NS"
for S in $SERVICES; do
  revision "$S" > "$TMP/before-$S"
done

kubectl apply -k "$TMP" || fail "kubectl apply a échoué"

for SS in $STATEFULSETS; do
  kubectl -n "$NS" rollout status statefulset/"$SS" --timeout="${TIMEOUT}s" || fail "statefulset/$SS n'est pas prêt"
done
for S in $SERVICES; do
  kubectl -n "$NS" rollout status deployment/"$S" --timeout="${TIMEOUT}s" || fail "deployment/$S n'est pas prêt"
done

echo "== Déploiement de '$TAG' terminé"
kubectl -n "$NS" get pods
