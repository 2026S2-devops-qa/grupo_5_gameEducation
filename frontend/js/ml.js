// Aba "Competencias e ML" (RF02 e RF05, Gabriel).
// O ADMIN escolhe qualquer colaborador; o COLABORADOR classifica so a propria competencia
// Treinamentos: so o ADMIN solicita, e a tabela se atualiza sozinha a cada 3 s.
// (o Core tambem barra com 403: a tela so esconde o que o usuario nao pode usar).
window.ABAS.ml = {
    titulo: 'Competências e ML',
    ordem: 30,
    componente: {
        props: ['api', 'usuario'],
        data() {
            return {
                colaboradores: [],
                colaboradorId: this.usuario.colaboradorId,
                nota: 78,
                resultado: null,
                classificando: false,
                mensagem: '',
                novo: { descricao: 'Retreino com novas avaliações', amostras: 2000 },
                treinamentos: [],
                solicitando: false,
                aviso: '',
                avisoErro: false,
                erroLista: '',
                timer: null,
                ativo: true
            };
        },
        template: `
            <div>
                <div v-if="mensagem" class="msg err">{{ mensagem }}</div>
                <div class="grid">
                    <div class="card">
                        <h2>Avaliar competência</h2>
                        <template v-if="usuario.admin">
                            <label>Colaborador</label>
                            <select v-model="colaboradorId">
                                <option v-for="c in colaboradores" :key="c.id" :value="c.id">{{ c.id }} - {{ c.nome }}</option>
                            </select>
                        </template>
                        <label>Nota da avaliação (0 a 100)</label>
                        <input v-model.number="nota" type="number" min="0" max="100" @keyup.enter="classificar" />
                        <button :disabled="classificando || !colaboradorId" @click="classificar">
                            {{ classificando ? 'Classificando...' : 'Classificar' }}
                        </button>
                    </div>
                    <div class="card">
                        <h2>Resultado</h2>
                        <p v-if="!resultado" class="vazio">Informe a nota e clique em Classificar.</p>
                        <table v-else>
                            <tbody>
                                <tr><th>Colaborador</th><td>{{ resultado.colaboradorId }}</td></tr>
                                <tr><th>Nível</th><td><span class="tag">{{ resultado.nivel }}</span></td></tr>
                                <tr><th>Confiança</th><td>{{ (resultado.confianca * 100).toFixed(1) }}%</td></tr>
                                <tr><th>Versão do modelo</th><td>{{ resultado.versaoModelo }}</td></tr>
                            </tbody>
                        </table>
                    </div>
                </div>

                <div v-if="aviso" class="msg" :class="avisoErro ? 'err' : 'ok'">{{ aviso }}</div>
                <div class="card" style="margin-top:20px" v-if="usuario.admin">
                    <h2>Solicitar treinamento do modelo</h2>
                    <div class="grid">
                        <div><label>Descrição</label><input v-model="novo.descricao" maxlength="200" /></div>
                        <div><label>Amostras (200 a 50000)</label><input v-model.number="novo.amostras" type="number" min="200" max="50000" /></div>
                    </div>
                    <button :disabled="solicitando" @click="solicitar">{{ solicitando ? 'Solicitando...' : 'Solicitar treinamento' }}</button>
                </div>
                <div class="card" style="margin-top:20px">
                    <h2>Treinamentos</h2>
                    <div v-if="erroLista" class="msg err">{{ erroLista }}</div>
                    <p v-if="treinamentos.length === 0" class="vazio">Nenhum treinamento solicitado.</p>
                    <table v-else>
                        <thead><tr><th>Id</th><th>Descrição</th><th>Amostras</th><th>Status</th><th>Acurácia</th><th>Versão</th><th>Atualizado</th></tr></thead>
                        <tbody>
                            <tr v-for="t in treinamentos" :key="t.id">
                                <td>{{ t.id }}</td>
                                <td>{{ t.descricao }}<div v-if="t.mensagem" class="vazio">{{ t.mensagem }}</div></td>
                                <td>{{ t.amostras }}</td>
                                <td><span class="tag" :class="{ admin: t.status === 'PENDENTE' }">{{ t.status }}</span></td>
                                <td>{{ t.acuracia == null ? '-' : (t.acuracia * 100).toFixed(1) + '%' }}</td>
                                <td>{{ t.versaoModelo ?? '-' }}</td>
                                <td>{{ new Date(t.atualizadoEm).toLocaleTimeString() }}</td>
                            </tr>
                        </tbody>
                    </table>
                </div>
            </div>`,
        methods: {
            async carregarColaboradores() {
                if (!this.usuario.admin) return;
                try {
                    this.colaboradores = await this.api('/api/colaboradores');
                    if (!this.colaboradorId && this.colaboradores.length) this.colaboradorId = this.colaboradores[0].id;
                } catch (e) {
                    this.mensagem = 'Não consegui carregar os colaboradores: ' + e.message;
                }
            },
            async classificar() {
                if (this.classificando || !this.colaboradorId) return;
                this.classificando = true;
                this.mensagem = '';
                this.resultado = null;
                try {
                    this.resultado = await this.api('/api/colaboradores/' + this.colaboradorId + '/competencia',
                        { method: 'POST', body: { notaAvaliacao: this.nota === '' ? null : this.nota } });
                } catch (e) {
                    this.mensagem = '(' + e.status + ') ' + e.message;
                } finally {
                    this.classificando = false;
                }
            },
            async solicitar() {
                if (this.solicitando) return;
                this.solicitando = true;
                try {
                    const t = await this.api('/api/treinamentos', { method: 'POST', body: this.novo });
                    this.aviso = 'Treinamento ' + t.id + ' aceito com status ' + t.status + '.';
                    this.avisoErro = false;
                } catch (e) {
                    this.aviso = '(' + e.status + ') ' + e.message;
                    this.avisoErro = true;
                } finally {
                    this.solicitando = false;
                }
                await this.carregarTreinamentos();
            },
            async carregarTreinamentos() {
                try {
                    this.treinamentos = await this.api('/api/treinamentos');
                    this.erroLista = '';
                } catch (e) {
                    this.erroLista = 'Não consegui carregar os treinamentos: ' + e.message;
                }
            },
            // Agenda a proxima consulta so depois que a anterior termina
            async acompanhar() {
                await this.carregarTreinamentos();
                if (this.ativo) this.timer = setTimeout(this.acompanhar, 3000);
            }
        },
        mounted() {
            this.carregarColaboradores();
            this.acompanhar();
        },
        unmounted() {
            this.ativo = false;
            clearTimeout(this.timer);
        }
    }
};
