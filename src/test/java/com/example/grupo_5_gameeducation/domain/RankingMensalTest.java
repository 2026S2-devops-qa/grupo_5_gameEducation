package com.example.grupo_5_gameeducation.domain;

import static com.example.grupo_5_gameeducation.domain.TipoParticipacao.COMENTARIO;
import static com.example.grupo_5_gameeducation.domain.TipoParticipacao.TOPICO;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.LocalDateTime;
import java.time.YearMonth;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * Testes de aceitacao da US2 - ranking mensal do forum (Gabriel Ferreira do Nascimento).
 *
 * Escritos na etapa RED, antes da implementacao. As etapas do ciclo estao nos commits da branch.
 * O cenario "o mesmo mes nao pode ser fechado duas vezes" esta no RankingServiceTest, porque
 * depende do que foi gravado.
 */
class RankingMensalTest {

    private static final YearMonth MES = YearMonth.of(2026, 11);
    private static final LocalDateTime DIA_5 = LocalDateTime.of(2026, 11, 5, 10, 0);
    private static final LocalDateTime DIA_9 = LocalDateTime.of(2026, 11, 9, 10, 0);
    private static final Long ANA = 1L;
    private static final Long BIA = 2L;

    private final RankingMensal ranking = new RankingMensal(MES);

    /**
     * Cenario 1
     *   Dado que no mes a Ana escreveu 2 topicos e a Bia fez 3 comentarios
     *   Quando o ranking for calculado
     *   Entao a Ana deve ter 4 pontos e a Bia 3
     *   E a Ana deve ser a vencedora
     */
    @Test
    @DisplayName("Cenario 1: quem tem mais pontos vence (topico = 2, comentario = 1)")
    void deveVencerQuemTemMaisPontos() {
        // ARRANGE
        registrar(ANA, TOPICO, 2);
        registrar(BIA, COMENTARIO, 3);

        // ACTION
        List<Desempenho> classificacao = ranking.classificacao();

        // ASSERT
        assertEquals(List.of(ANA, BIA), classificacao.stream().map(Desempenho::alunoId).toList());
        assertEquals(4, classificacao.get(0).pontos());
        assertEquals(3, classificacao.get(1).pontos());
        assertEquals(ANA, ranking.vencedor().orElseThrow().alunoId());
    }

    /**
     * Cenario 2
     *   Dado que a Ana escreveu 1 topico e a Bia fez 2 comentarios (2 pontos cada)
     *   Quando o ranking for calculado
     *   Entao a Bia deve vencer, porque ajudou mais colegas
     */
    @Test
    @DisplayName("Cenario 2: empate em pontos, vence quem tem mais comentarios")
    void deveDesempatarPorComentarios() {
        registrar(ANA, TOPICO, 1);
        registrar(BIA, COMENTARIO, 2);

        assertEquals(BIA, ranking.vencedor().orElseThrow().alunoId());
    }

    /**
     * Cenario 3
     *   Dado que a Ana e a Bia tem os mesmos topicos e os mesmos comentarios
     *   E a Bia participou primeiro no mes
     *   Quando o ranking for calculado
     *   Entao a Bia deve vencer
     */
    @Test
    @DisplayName("Cenario 3: empate em pontos e comentarios, vence quem participou primeiro")
    void deveDesempatarPelaPrimeiraParticipacao() {
        ranking.registrar(ANA, TOPICO, DIA_9);
        ranking.registrar(BIA, TOPICO, DIA_5);

        assertEquals(BIA, ranking.vencedor().orElseThrow().alunoId());
    }

    @Test
    @DisplayName("A primeira participacao e a mais antiga, mesmo registrada fora de ordem")
    void deveGuardarAParticipacaoMaisAntiga() {
        ranking.registrar(ANA, TOPICO, DIA_9);
        ranking.registrar(ANA, COMENTARIO, DIA_5);

        assertEquals(new Desempenho(ANA, 1, 1, DIA_5), ranking.vencedor().orElseThrow());
    }

    @Test
    @DisplayName("Empate total: vence o menor id, para o resultado ser sempre o mesmo")
    void deveSerDeterministicoNoEmpateTotal() {
        ranking.registrar(BIA, TOPICO, DIA_5);
        ranking.registrar(ANA, TOPICO, DIA_5);

        assertEquals(ANA, ranking.vencedor().orElseThrow().alunoId());
    }

    @Test
    @DisplayName("Totais ja somados (do banco) se juntam aos registros do mesmo aluno")
    void deveIncluirTotaisJaSomados() {
        ranking.incluir(new Desempenho(ANA, 5, 11, DIA_5));
        ranking.registrar(ANA, COMENTARIO, DIA_9);

        Desempenho vencedor = ranking.vencedor().orElseThrow();
        assertEquals(new Desempenho(ANA, 5, 12, DIA_5), vencedor);
        assertEquals(22, vencedor.pontos());
    }

    @Test
    @DisplayName("Mes sem participacao nao tem vencedor")
    void naoDeveTerVencedorSemParticipacao() {
        assertTrue(ranking.classificacao().isEmpty());
        assertTrue(ranking.vencedor().isEmpty());
    }

    @Test
    @DisplayName("Participacao de outro mes e recusada")
    void deveRecusarParticipacaoDeOutroMes() {
        LocalDateTime dezembro = LocalDateTime.of(2026, 12, 1, 0, 0);

        assertThrows(IllegalArgumentException.class, () -> ranking.registrar(ANA, TOPICO, dezembro));
    }

    private void registrar(Long alunoId, TipoParticipacao tipo, int vezes) {
        for (int i = 0; i < vezes; i++) {
            ranking.registrar(alunoId, tipo, DIA_5);
        }
    }
}
