// Test de charge Collecta (k6) — parcours utilisateur complet via le gateway.
//
// Parcours d'une itération : (inscription au 1er passage) -> créer une collection -> créer un item
//   -> lire la liste d'items -> lire les collections + compteurs -> nettoyer (supprimer item et collection).
//
// Chauffe : avant la charge, setup() déroule un parcours complet avec un compte jetable. Ces requêtes portent le tag
// endpoint=warmup : elles absorbent le démarrage à froid des services (chargement des classes Java, connexions à la
// base) sans fausser les seuils, mais restent visibles dans le résumé ({ endpoint:warmup }).
//
// Profils (variable PROFILE) :
//   smoke  : 1 utilisateur pendant ~45 s — vérifie que le script et la stack fonctionnent
//   load   : montée à 10 utilisateurs sur ~3 min — charge normale (défaut)
//   hpa    : montée à 30 utilisateurs sur ~6 min — pour observer l'autoscaling (kubectl get hpa -w)
//   stress : montée à 60 utilisateurs sur ~5 min — pour trouver la limite
//
// Variables : BASE_URL (défaut http://localhost:8085), PROFILE (défaut load).
import http from 'k6/http';
import { check, group, sleep } from 'k6';
import { Rate } from 'k6/metrics';

const BASE_URL = __ENV.BASE_URL || 'http://localhost:8085';
const API = `${BASE_URL}/api/v1`;
const PROFILE = __ENV.PROFILE || 'load';

const PROFILES = {
  // 1 seul utilisateur : on le démarre tout de suite (5 s) puis on le maintient, sinon k6 ne l'active qu'à la fin de la montée
  smoke: [
    { duration: '5s', target: 1 },
    { duration: '40s', target: 1 },
  ],
  load: [
    { duration: '30s', target: 5 },
    { duration: '2m', target: 10 },
    { duration: '30s', target: 0 },
  ],
  hpa: [
    { duration: '1m', target: 10 },
    { duration: '4m', target: 30 },
    { duration: '1m', target: 0 },
  ],
  stress: [
    { duration: '1m', target: 20 },
    { duration: '3m', target: 60 },
    { duration: '1m', target: 0 },
  ],
};

if (!PROFILES[PROFILE]) {
  throw new Error(`PROFILE inconnu : ${PROFILE} (smoke, load, hpa, stress)`);
}

const errors = new Rate('business_errors');

export const options = {
  scenarios: {
    parcours: {
      executor: 'ramping-vus',
      startVUs: 0,
      stages: PROFILES[PROFILE],
      gracefulRampDown: '15s',
    },
  },
  thresholds: {
    // Le test doit réellement avoir tourné : sans ces seuils, un test qui n'envoie aucune requête passerait « au vert »
    http_reqs: ['count>0'],
    iterations: ['count>0'],
    checks: ['rate>0.99'],
    // Moins de 1 % de requêtes en erreur, et moins de 1 % de vérifications métier échouées
    http_req_failed: ['rate<0.01'],
    business_errors: ['rate<0.01'],
    // 95 % des requêtes sous 500 ms, sauf inscription/connexion (hachage du mot de passe, plus lent)
    'http_req_duration{endpoint:api}': ['p(95)<500'],
    'http_req_duration{endpoint:auth}': ['p(95)<1500'],
    // Chauffe : seuil très large, uniquement pour afficher ces mesures dans le résumé
    'http_req_duration{endpoint:warmup}': ['max<120000'],
  },
};

const JSON_HEADERS = { 'Content-Type': 'application/json' };

// État propre à chaque utilisateur virtuel (une VM k6 par VU)
let session = null;
// __ITER n'existe pas dans setup() (seulement dans les parcours des utilisateurs virtuels)
const iter = () => (typeof __ITER === 'undefined' ? 0 : __ITER);
// 'warmup' pendant setup(), 'run' ensuite : décide du tag des requêtes
let phase = 'run';
const tag = (kind) => (phase === 'warmup' ? 'warmup' : kind);

function authHeaders() {
  return { headers: { ...JSON_HEADERS, Authorization: `Bearer ${session.accessToken}` } };
}

function register() {
  const email = `k6-${__VU}-${Date.now()}-${Math.floor(Math.random() * 1e6)}@example.test`;
  const password = 'K6-Password-123!';
  const res = http.post(`${API}/auth/register`, JSON.stringify({ email, password }), {
    headers: JSON_HEADERS,
    tags: { endpoint: tag('auth'), name: 'POST /auth/register' },
  });
  const ok = check(res, { 'inscription 200/201': (r) => r.status === 200 || r.status === 201 });
  errors.add(!ok);
  if (!ok) return false;
  session = { email, password, accessToken: res.json('accessToken') };
  return true;
}

function relogin() {
  const res = http.post(`${API}/auth/login`,
    JSON.stringify({ email: session.email, password: session.password }), {
      headers: JSON_HEADERS,
      tags: { endpoint: tag('auth'), name: 'POST /auth/login' },
    });
  const ok = check(res, { 'connexion 200': (r) => r.status === 200 });
  errors.add(!ok);
  if (ok) session.accessToken = res.json('accessToken');
  return ok;
}

// Appel API authentifié ; si le jeton a expiré (401), on se reconnecte une fois et on réessaie.
function api(method, path, body, name) {
  const params = { ...authHeaders(), tags: { endpoint: tag('api'), name: `${method} ${name}` } };
  const payload = body === null ? null : JSON.stringify(body);
  let res = http.request(method, `${API}${path}`, payload, params);
  if (res.status === 401 && relogin()) {
    res = http.request(method, `${API}${path}`, payload,
      { ...authHeaders(), tags: params.tags });
  }
  return res;
}

const isOk = (r) => r.status >= 200 && r.status < 300;

// Un parcours complet (utilise la session courante)
function parcours() {
  let collectionId = null;
  let itemId = null;

  group('créer une collection', () => {
    const res = api('POST', '/collections',
      { name: `Collection k6 ${__VU}-${iter()}`, description: 'Créée par le test de charge', type: 'book' },
      '/collections');
    const ok = check(res, { 'collection créée': isOk });
    errors.add(!ok);
    if (ok) collectionId = res.json('id');
  });
  if (!collectionId) {
    sleep(1);
    return;
  }

  group('ajouter un item', () => {
    const res = api('POST', `/collections/${collectionId}/items`, {
      title: `Livre k6 ${__VU}-${iter()}`,
      subtitle: null,
      creator: 'Auteur de test',
      coverMediaId: null,
      rating: 1 + (iter() % 5),
      status: 'Wishlist',
      notes: 'Item généré par k6',
      metadata: { pages: 100 + (iter() % 300) },
      tags: ['k6', 'charge'],
    }, '/collections/{id}/items');
    const ok = check(res, { 'item créé': isOk });
    errors.add(!ok);
    if (ok) itemId = res.json('id');
  });

  group('consulter', () => {
    let res = api('GET', `/collections/${collectionId}/items`, null, '/collections/{id}/items');
    let ok = check(res, { 'liste des items': isOk });
    errors.add(!ok);

    res = api('GET', '/collections?size=20&page=0', null, '/collections');
    ok = check(res, { 'liste des collections': isOk });
    errors.add(!ok);

    res = api('GET', `/items/counts?collectionIds=${collectionId}`, null, '/items/counts');
    ok = check(res, { 'compteurs d\'items': isOk });
    errors.add(!ok);

    if (itemId) {
      res = api('GET', `/items/${itemId}`, null, '/items/{id}');
      ok = check(res, { 'détail d\'un item': isOk });
      errors.add(!ok);
    }
  });

  sleep(1); // pause de lecture, comme un vrai utilisateur

  group('nettoyer', () => {
    if (itemId) api('DELETE', `/items/${itemId}`, null, '/items/{id}');
    api('DELETE', `/collections/${collectionId}/items`, null, '/collections/{id}/items');
    const res = api('DELETE', `/collections/${collectionId}`, null, '/collections/{id}');
    const ok = check(res, { 'collection supprimée': isOk });
    errors.add(!ok);
  });

  sleep(1);
}

export function setup() {
  phase = 'warmup';
  if (register()) {
    parcours();
  }
  session = null;
  phase = 'run';
}

export default function () {
  if (!session && !register()) {
    sleep(2);
    return;
  }
  parcours();
}
