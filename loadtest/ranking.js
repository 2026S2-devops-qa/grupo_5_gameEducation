// Escalabilidade do ranking (ASR do ADR-001): 300 usuarios lendo e 50 registrando participacoes.
// Caminho real: gateway (JWT) -> Core -> Postgres. Cada usuario espera 1 s entre uma acao e outra.
// docker run --rm -i --network host grafana/k6 run - < loadtest/ranking.js
import http from 'k6/http';
import { check, sleep } from 'k6';

const BASE = __ENV.BASE_URL || 'http://localhost:8080';
const JSON_HEADERS = { 'Content-Type': 'application/json' };

export const options = {
    scenarios: {
        leitura: { executor: 'constant-vus', vus: 300, duration: '1m', exec: 'ler' },
        escrita: { executor: 'constant-vus', vus: 50, duration: '1m', exec: 'registrar' },
    },
    thresholds: {
        'http_req_duration{scenario:leitura}': ['p(95)<2000'],
        'http_req_duration{scenario:escrita}': ['p(95)<2000'],
        http_req_failed: ['rate<0.01'],
        checks: ['rate>0.99'],
    },
};

export function setup() {
    const res = http.post(`${BASE}/auth/login`, JSON.stringify({ login: 'ana', senha: 'ana123' }), { headers: JSON_HEADERS });
    if (res.status !== 200) throw new Error(`login falhou: ${res.status}`);
    const headers = { ...JSON_HEADERS, Authorization: `Bearer ${res.json('token')}` };
    const alunos = http.get(`${BASE}/api/alunos`, { headers }).json().map((a) => a.id);
    if (alunos.length === 0) throw new Error('cadastre ao menos 1 aluno');
    return { headers, alunos };
}

export function ler(dados) {
    const res = http.get(`${BASE}/api/ranking?top=10`, { headers: dados.headers });
    check(res, { 'leu o ranking': (r) => r.status === 200 && r.body.includes('"pontos"') });
    sleep(1);
}

export function registrar(dados) {
    const alunoId = dados.alunos[Math.floor(Math.random() * dados.alunos.length)];
    const tipo = Math.random() < 0.3 ? 'TOPICO' : 'COMENTARIO';
    const res = http.post(`${BASE}/api/ranking/participacoes`, JSON.stringify({ alunoId, tipo }), { headers: dados.headers });
    check(res, { 'registrou': (r) => r.status === 201 });
    sleep(1);
}
