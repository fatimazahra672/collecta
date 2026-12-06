import http from 'k6/http';
import { check } from 'k6';

// D-1 : 20 req/s pendant une mise a jour progressive, 0 erreur 5xx attendue.
export const options = {
  scenarios: {
    d1: {
      executor: 'constant-arrival-rate',
      rate: 20,
      timeUnit: '1s',
      duration: '8m',
      preAllocatedVUs: 30,
      maxVUs: 100,
    },
  },
  thresholds: {
    http_req_failed: ['rate==0'],
  },
};

export default function () {
  const r = http.get(`${__ENV.BASE}/api/v1/public/collections/${__ENV.SHARE}`);
  check(r, { 'pas de 5xx': (x) => x.status < 500, 'statut 200': (x) => x.status === 200 });
}
