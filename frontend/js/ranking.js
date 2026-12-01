// Aba "Ranking" (US2 e feedback da AC2, Gabriel).
// Todos registram participacoes e veem o ranking. So o ADMIN fecha um mes encerrado
// (o gateway e o Core tambem barram: a tela so esconde o que o usuario nao pode usar).
function mesAtual() {
    const hoje = new Date();
    return hoje.getFullYear() + '-' + String(hoje.getMonth() + 1).padStart(2, '0');
}

window.ABAS.ranking = {
    titulo: 'Ranking',
    ordem: 40,
    componente: {
        props: ['api', 'usuario'],
        data() {
            return {
                mes: mesAtual(),
                posicoes: [],
                alunos: [],
                alunoId: null,
                ocupado: false,
                mensagem: '',
                erro: false
            };
        },
        computed: {
            mesEncerrado() {
                return this.mes !== '' && this.mes < mesAtual();
            }
        },
        template: `
            <div>
                <div v-if="mensagem" class="msg" :class="erro ? 'err' : 'ok'">{{ mensagem }}</div>

                <div class="card">
                    <div style="display:flex;justify-content:space-between;align-items:center;gap:12px;flex-wrap:wrap;margin-bottom:12px">
                        <h2 style="margin:0">Ranking do fórum</h2>
                        <input v-model="mes" type="month" style="width:auto;margin:0" @change="carregarRanking" />
                    </div>
                    <p v-if="posicoes.length === 0" class="vazio">Nenhuma participação neste mês.</p>
                    <table v-else>
                        <thead><tr><th>Posição</th><th>Aluno</th><th>Tópicos</th><th>Comentários</th><th>Pontos</th></tr></thead>
                        <tbody>
                            <tr v-for="p in posicoes" :key="p.alunoId">
                                <td>{{ p.posicao }}º</td>
                                <td>{{ p.alunoId }} - {{ p.nome }}</td>
                                <td>{{ p.topicos }}</td><td>{{ p.comentarios }}</td>
                                <td><span class="tag">{{ p.pontos }}</span></td>
                            </tr>
                        </tbody>
                    </table>
                    <p class="vazio" style="margin-bottom:0">Tópico vale 2 pontos e comentário vale 1. No empate, vence quem tem mais comentários e, depois, quem participou primeiro.</p>
                </div>

                <div class="grid" style="margin-top:20px">
                    <div class="card">
                        <h2>Registrar participação</h2>
                        <label>Aluno</label>
                        <select v-model="alunoId">
                            <option v-for="a in alunos" :key="a.id" :value="a.id">{{ a.id }} - {{ a.nome }}</option>
                        </select>
                        <div style="display:grid;grid-template-columns:1fr 1fr;gap:8px">
                            <button :disabled="ocupado || !alunoId" @click="registrar('TOPICO')">Novo tópico (+2)</button>
                            <button :disabled="ocupado || !alunoId" @click="registrar('COMENTARIO')">Novo comentário (+1)</button>
                        </div>
                        <p class="vazio" style="margin-bottom:0">Entra sempre no mês atual.</p>
                    </div>
                    <div class="card" v-if="usuario.admin">
                        <h2>Fechar mês</h2>
                        <p class="vazio">O vencedor de {{ mes || 'um mês' }} ganha 1 curso liberado. Só dá para fechar um mês que já terminou, uma única vez.</p>
                        <button :disabled="ocupado || !mesEncerrado" @click="fechar">Fechar {{ mes }}</button>
                    </div>
                </div>
            </div>`,
        methods: {
            notificar(texto, ehErro = false) {
                this.mensagem = texto;
                this.erro = ehErro;
            },
            async carregarRanking() {
                const mes = this.mes;
                if (!mes) { this.posicoes = []; return; }
                try {
                    const posicoes = await this.api('/api/ranking?mes=' + encodeURIComponent(mes) + '&top=10');
                    // Ignora a resposta se o mes ja mudou enquanto ela vinha
                    if (mes === this.mes) this.posicoes = posicoes;
                } catch (e) {
                    this.posicoes = [];
                    this.notificar('Não consegui carregar o ranking: ' + e.message, true);
                }
            },
            async carregarAlunos() {
                try {
                    this.alunos = await this.api('/api/alunos');
                    if (!this.alunoId && this.alunos.length) this.alunoId = this.alunos[0].id;
                } catch (e) {
                    this.notificar('Não consegui carregar os alunos: ' + e.message, true);
                }
            },
            async registrar(tipo) {
                if (this.ocupado) return;
                this.ocupado = true;
                try {
                    await this.api('/api/ranking/participacoes', { method: 'POST', body: { alunoId: this.alunoId, tipo } });
                    this.notificar((tipo === 'TOPICO' ? 'Tópico' : 'Comentário') + ' registrado.');
                    this.mes = mesAtual();
                    await this.carregarRanking();
                } catch (e) {
                    this.notificar('(' + e.status + ') ' + e.message, true);
                } finally {
                    this.ocupado = false;
                }
            },
            async fechar() {
                if (this.ocupado) return;
                this.ocupado = true;
                try {
                    const f = await this.api('/api/ranking/fechamentos/' + this.mes, { method: 'POST' });
                    this.notificar('Mês ' + f.mes + ' fechado.');
                    const aluno = await this.api('/api/alunos/' + f.vencedorAlunoId);
                    this.notificar('Mês ' + f.mes + ' fechado. ' + aluno.nome + ' venceu e ganhou +' + f.cursosBonus
                        + ' curso (agora tem ' + aluno.cursosLiberados + ' liberado(s)).');
                } catch (e) {
                    this.notificar('(' + e.status + ') ' + e.message, true);
                } finally {
                    this.ocupado = false;
                }
            }
        },
        mounted() {
            this.carregarRanking();
            this.carregarAlunos();
        }
    }
};
