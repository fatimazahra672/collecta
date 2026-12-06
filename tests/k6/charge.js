import http from 'k6/http';
import { check, sleep } from 'k6';

// D-4 : charge de 100 utilisateurs virtuels sur l'endpoint public de partage.
export const options = {
  stages: [
    { duration: '30s', target: 100 },
    { duration: '2m', target: 100 },
    { duration: '30s', target: 0 },
  ],
  thresholds: {
    http_req_duration: ['p(95)<500'],
    http_req_failed: ['rate<0.01'],
  },
};

export default function () {
  const r = http.get(`${__ENV.BASE}/api/v1/public/collections/${__ENV.SHARE}`);
  check(r, { 'statut 200': (x) => x.status === 200 });
  sleep(1);
}
