// RNF01: 95% das classificacoes em ate 2 s, com 300 usuarios simultaneos.
// Caminho real completo: gateway (JWT) -> Core -> ml-service. Sem pausa entre as chamadas (pior caso).
// docker run --rm -i --network host grafana/k6 run - < loadtest/classificacao.js
import http from 'k6/http';
import { check } from 'k6';

const BASE = __ENV.BASE_URL || 'http://localhost:8080';
const JSON_HEADERS = { 'Content-Type': 'application/json' };

export const options = {
    vus: 300,
    duration: '1m',
    thresholds: {
        http_req_duration: ['p(95)<2000'],
        http_req_failed: ['rate<0.01'],
        checks: ['rate>0.99'],
    },
};

export function setup() {
    const res = http.post(`${BASE}/auth/login`, JSON.stringify({ login: 'ana', senha: 'ana123' }), { headers: JSON_HEADERS });
    if (res.status !== 200) throw new Error(`login falhou: ${res.status}`);
    return { token: res.json('token') };
}

export default function (dados) {
    const res = http.post(
        `${BASE}/api/colaboradores/1/competencia`,
        JSON.stringify({ notaAvaliacao: Math.floor(Math.random() * 101) }),
        { headers: { ...JSON_HEADERS, Authorization: `Bearer ${dados.token}` } },
    );
    check(res, { 'classificou': (r) => r.status === 200 && r.body.includes('"nivel"') });
}
