import http from 'k6/http';
import { check, sleep } from 'k6';

const USERS = 'http://localhost:8081';
const FARMS = 'http://localhost:8082';
const SIM   = 'http://localhost:8087';
const JSONH = { 'Content-Type': 'application/json' };

export const options = {
  stages: [
    { duration: '10s', target: 20 },   // montee
    { duration: '30s', target: 20 },   // palier : 20 utilisateurs simultanes
    { duration: '5s',  target: 0 },
  ],
  thresholds: {
    http_req_failed: ['rate<0.01'],
    'http_req_duration{name:login}': ['p(95)<500'],
    'http_req_duration{name:farms}': ['p(95)<500'],
    'http_req_duration{name:water}': ['p(95)<500'],
  },
};

export function setup() {
  const r = Math.floor(Math.random() * 1e6);
  const adm = http.post(`${USERS}/api/auth/login`,
    JSON.stringify({ email: 'admin@aquasol.com', password: 'Admin123!' }), { headers: JSONH });
  const adminToken = adm.json('token');
  http.post(`${USERS}/api/users`, JSON.stringify({
    email: `perf${r}@test.com`, password: 'Farmer123!',
    firstName: 'Perf', lastName: 'Test', role: 'AGRICULTEUR' }),
    { headers: { ...JSONH, Authorization: `Bearer ${adminToken}` } });
  const f = http.post(`${USERS}/api/auth/login`,
    JSON.stringify({ email: `perf${r}@test.com`, password: 'Farmer123!' }), { headers: JSONH });
  return { email: `perf${r}@test.com`, token: f.json('token') };
}

export default function (d) {
  const auth = { headers: { Authorization: `Bearer ${d.token}` } };

  let res = http.post(`${USERS}/api/auth/login`,
    JSON.stringify({ email: d.email, password: 'Farmer123!' }),
    { headers: JSONH, tags: { name: 'login' } });
  check(res, { 'login 200': (x) => x.status === 200 });

  res = http.get(`${FARMS}/api/farms`, { ...auth, tags: { name: 'farms' } });
  check(res, { 'farms 200': (x) => x.status === 200 });

  res = http.get(`${SIM}/api/simulation/water/current`, { ...auth, tags: { name: 'water' } });
  check(res, { 'water 200': (x) => x.status === 200 });

  sleep(1);
}