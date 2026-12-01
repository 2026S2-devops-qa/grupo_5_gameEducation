package com.example.grupo_5_gameeducation.ranking.internal;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.example.grupo_5_gameeducation.comum.erro.AcessoNegadoException;
import com.example.grupo_5_gameeducation.comum.erro.ConflitoException;
import com.example.grupo_5_gameeducation.comum.erro.NaoEncontradoException;
import com.example.grupo_5_gameeducation.comum.erro.RequisicaoInvalidaException;
import com.example.grupo_5_gameeducation.comum.identidade.Solicitante;
import com.example.grupo_5_gameeducation.cursos.api.CursosApi;
import com.example.grupo_5_gameeducation.domain.Desempenho;
import com.example.grupo_5_gameeducation.domain.TipoParticipacao;
import com.example.grupo_5_gameeducation.ranking.api.PosicaoRankingResponse;
import com.example.grupo_5_gameeducation.ranking.api.RegistrarParticipacaoRequest;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.YearMonth;
import java.time.ZoneId;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DataIntegrityViolationException;

/** Caso de uso do ranking, com o banco e o modulo cursos mockados. */
class RankingServiceTest {

    private static final YearMonth NOVEMBRO = YearMonth.of(2026, 11);
    private static final YearMonth DEZEMBRO = YearMonth.of(2026, 12);
    private static final LocalDateTime DIA_5 = LocalDateTime.of(2026, 11, 5, 10, 0);
    private static final Solicitante ADMIN = new Solicitante("admin", Set.of("ADMIN"), null);

    private final ParticipacaoRepository participacoes = mock(ParticipacaoRepository.class);
    private final FechamentoMensalRepository fechamentos = mock(FechamentoMensalRepository.class);
    private final CursosApi cursos = mock(CursosApi.class);
    private final RankingService service = servicoEm("2026-12-10T12:00:00Z");

    @Test
    @DisplayName("Fechar o mes grava o vencedor e bonifica 1 curso uma unica vez")
    void fecha() {
        comParticipacoesEmNovembro();

        assertThat(service.fechar(NOVEMBRO, ADMIN).vencedorAlunoId()).isEqualTo(2L);

        verify(fechamentos).saveAndFlush(any());
        verify(cursos, times(1)).bonificar(eq(2L), eq(1), any());
    }

    /**
     * Cenario 4
     *   Dado que o ranking de novembro ja foi fechado
     *   Quando o ADMIN tentar fechar novembro de novo
     *   Entao o sistema deve recusar (409)
     *   E nenhum curso deve ser bonificado
     */
    @Test
    @DisplayName("Cenario 4: o mesmo mes nao pode ser fechado duas vezes")
    void naoFechaDuasVezes() {
        comParticipacoesEmNovembro();
        when(fechamentos.existsByMes("2026-11")).thenReturn(true);

        assertThatThrownBy(() -> service.fechar(NOVEMBRO, ADMIN)).isInstanceOf(ConflitoException.class);
        verify(cursos, never()).bonificar(any(), anyInt(), any());
    }

    @Test
    @DisplayName("Dois fechamentos ao mesmo tempo: a constraint do banco segura e o segundo nao bonifica")
    void fechamentoConcorrente() {
        comParticipacoesEmNovembro();
        when(fechamentos.saveAndFlush(any())).thenThrow(new DataIntegrityViolationException("mes"));

        assertThatThrownBy(() -> service.fechar(NOVEMBRO, ADMIN)).isInstanceOf(ConflitoException.class);
        verify(cursos, never()).bonificar(any(), anyInt(), any());
    }

    @Test
    @DisplayName("Mes atual ainda nao pode ser fechado")
    void mesAtual() {
        assertThatThrownBy(() -> service.fechar(DEZEMBRO, ADMIN))
                .isInstanceOf(RequisicaoInvalidaException.class).hasMessageContaining("ainda nao terminou");
    }

    @Test
    @DisplayName("O mes vira no horario de Brasilia, e nao no UTC")
    void viradaDoMes() {
        comParticipacoesEmNovembro();
        // 01/12 02:00 UTC ainda e 30/11 23:00 em Brasilia
        assertThatThrownBy(() -> servicoEm("2026-12-01T02:00:00Z").fechar(NOVEMBRO, ADMIN))
                .isInstanceOf(RequisicaoInvalidaException.class);
        assertThat(servicoEm("2026-12-01T03:00:00Z").fechar(NOVEMBRO, ADMIN).mes()).isEqualTo(NOVEMBRO);
    }

    @Test
    @DisplayName("Mes sem participacao nao fecha")
    void semParticipacao() {
        assertThatThrownBy(() -> service.fechar(YearMonth.of(2026, 10), ADMIN))
                .isInstanceOf(RequisicaoInvalidaException.class).hasMessageContaining("participacoes");
        verify(fechamentos, never()).saveAndFlush(any());
    }

    @Test
    @DisplayName("So ADMIN fecha o mes")
    void colaboradorNaoFecha() {
        Solicitante ana = new Solicitante("ana", Set.of("COLABORADOR"), 1L);
        assertThatThrownBy(() -> service.fechar(NOVEMBRO, ana)).isInstanceOf(AcessoNegadoException.class);
    }

    @Test
    @DisplayName("Classificacao numera as posicoes, respeita o top e busca os nomes de uma vez")
    void classificacao() {
        comParticipacoesEmNovembro();
        when(cursos.nomesPorId(List.of(2L))).thenReturn(Map.of(2L, "Bia"));

        assertThat(service.classificacao(NOVEMBRO, 1))
                .containsExactly(new PosicaoRankingResponse(1, 2L, "Bia", 2, 6, 10));
        verify(cursos, times(1)).nomesPorId(anyCollection());
    }

    @Test
    @DisplayName("top ou ano fora da faixa da 400")
    void parametrosInvalidos() {
        assertThatThrownBy(() -> service.classificacao(NOVEMBRO, 0)).isInstanceOf(RequisicaoInvalidaException.class);
        assertThatThrownBy(() -> service.classificacao(NOVEMBRO, 101)).isInstanceOf(RequisicaoInvalidaException.class);
        assertThatThrownBy(() -> service.classificacao(YearMonth.of(1999, 1), 10))
                .isInstanceOf(RequisicaoInvalidaException.class);
        assertThatThrownBy(() -> service.classificacao(YearMonth.of(10000, 1), 10))
                .isInstanceOf(RequisicaoInvalidaException.class);
    }

    @Test
    @DisplayName("Participacao de aluno inexistente da 404 e nao e gravada")
    void alunoInexistente() {
        assertThatThrownBy(() -> service.registrar(new RegistrarParticipacaoRequest(99L, TipoParticipacao.TOPICO)))
                .isInstanceOf(NaoEncontradoException.class);
        verify(participacoes, never()).save(any());
    }

    private RankingService servicoEm(String instante) {
        return new RankingService(participacoes, fechamentos, cursos,
                Clock.fixed(Instant.parse(instante), ZoneId.of("America/Sao_Paulo")));
    }

    private void comParticipacoesEmNovembro() {
        when(participacoes.somarPorAluno(NOVEMBRO.atDay(1).atStartOfDay(), DEZEMBRO.atDay(1).atStartOfDay()))
                .thenReturn(List.of(new Desempenho(1L, 4, 2, DIA_5), new Desempenho(2L, 2, 6, DIA_5)));
    }
}
