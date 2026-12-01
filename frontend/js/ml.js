// Aba "Competencias e ML" (RF02, Gabriel).
// O ADMIN escolhe qualquer colaborador; o COLABORADOR classifica so a propria competencia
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
                mensagem: ''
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
            }
        },
        mounted() {
            this.carregarColaboradores();
        }
    }
};
