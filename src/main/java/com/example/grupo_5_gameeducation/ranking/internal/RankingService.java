package com.example.grupo_5_gameeducation.ranking.internal;

import com.example.grupo_5_gameeducation.comum.erro.AcessoNegadoException;
import com.example.grupo_5_gameeducation.comum.erro.ConflitoException;
import com.example.grupo_5_gameeducation.comum.erro.NaoEncontradoException;
import com.example.grupo_5_gameeducation.comum.erro.RequisicaoInvalidaException;
import com.example.grupo_5_gameeducation.comum.identidade.Solicitante;
import com.example.grupo_5_gameeducation.cursos.api.CursosApi;
import com.example.grupo_5_gameeducation.domain.Desempenho;
import com.example.grupo_5_gameeducation.domain.RankingMensal;
import com.example.grupo_5_gameeducation.ranking.api.FechamentoResponse;
import com.example.grupo_5_gameeducation.ranking.api.ParticipacaoResponse;
import com.example.grupo_5_gameeducation.ranking.api.PosicaoRankingResponse;
import com.example.grupo_5_gameeducation.ranking.api.RankingApi;
import com.example.grupo_5_gameeducation.ranking.api.RegistrarParticipacaoRequest;
import java.time.Clock;
import java.time.LocalDateTime;
import java.time.YearMonth;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.IntStream;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Servico de aplicacao da US2. A regra de pontos e desempate e do dominio ({@link RankingMensal}).
 * Usa o modulo cursos so pelo contrato publico {@link CursosApi}.
 */
@Service
@Transactional(readOnly = true)
class RankingService implements RankingApi {

    static final int CURSOS_BONUS = 1;
    private static final int TOP_MAXIMO = 100;
    private static final int ANO_MINIMO = 2000;
    private static final int ANO_MAXIMO = 9999;

    private final ParticipacaoRepository participacoes;
    private final FechamentoMensalRepository fechamentos;
    private final CursosApi cursos;
    private final Clock relogio;

    RankingService(ParticipacaoRepository participacoes, FechamentoMensalRepository fechamentos,
            CursosApi cursos, Clock relogio) {
        this.participacoes = participacoes;
        this.fechamentos = fechamentos;
        this.cursos = cursos;
        this.relogio = relogio;
    }

    @Override
    @Transactional
    public ParticipacaoResponse registrar(RegistrarParticipacaoRequest request) {
        if (cursos.nomesPorId(Set.of(request.alunoId())).isEmpty()) {
            throw new NaoEncontradoException("Aluno nao encontrado: " + request.alunoId());
        }
        LocalDateTime agora = LocalDateTime.now(relogio);
        ParticipacaoEntity nova = participacoes.save(
                new ParticipacaoEntity(request.alunoId(), request.tipo(), agora));
        return new ParticipacaoResponse(nova.getId(), request.alunoId(), request.tipo(), agora);
    }

    @Override
    public List<PosicaoRankingResponse> classificacao(YearMonth mes, int top) {
        if (top < 1 || top > TOP_MAXIMO) {
            throw new RequisicaoInvalidaException("top deve ficar entre 1 e " + TOP_MAXIMO + ".");
        }
        List<Desempenho> primeiros = montar(mes == null ? YearMonth.now(relogio) : mes)
                .classificacao().stream().limit(top).toList();
        Map<Long, String> nomes = cursos.nomesPorId(primeiros.stream().map(Desempenho::alunoId).toList());
        return IntStream.range(0, primeiros.size())
                .mapToObj(i -> paraResponse(i + 1, primeiros.get(i), nomes))
                .toList();
    }

    /**
     * So fecha mes encerrado: como a participacao e sempre registrada no mes atual, o resultado de
     * um mes fechado nao muda mais. O fechamento e o bonus ficam na mesma transacao.
     */
    @Override
    @Transactional
    public FechamentoResponse fechar(YearMonth mes, Solicitante solicitante) {
        // Defesa em profundidade: o gateway ja barra, mas o Core confere de novo.
        if (!solicitante.isAdmin()) {
            throw new AcessoNegadoException("Apenas ADMIN pode fechar o mes do ranking.");
        }
        if (!mes.isBefore(YearMonth.now(relogio))) {
            throw new RequisicaoInvalidaException("O mes " + mes + " ainda nao terminou.");
        }
        if (fechamentos.existsByMes(mes.toString())) {
            throw jaFechado(mes);
        }
        Long vencedor = montar(mes).vencedor()
                .orElseThrow(() -> new RequisicaoInvalidaException("O mes " + mes + " nao teve participacoes."))
                .alunoId();
        try {
            fechamentos.saveAndFlush(new FechamentoMensalEntity(mes, vencedor, LocalDateTime.now(relogio)));
        } catch (DataIntegrityViolationException e) {
            // Outra requisicao fechou entre a checagem e o insert: a constraint unica segura.
            throw jaFechado(mes);
        }
        cursos.bonificar(vencedor, CURSOS_BONUS, "Vencedor do ranking de " + mes);
        return new FechamentoResponse(mes, vencedor, CURSOS_BONUS);
    }

    private RankingMensal montar(YearMonth mes) {
        if (mes.getYear() < ANO_MINIMO || mes.getYear() > ANO_MAXIMO) {
            throw new RequisicaoInvalidaException("Mes invalido: " + mes);
        }
        RankingMensal ranking = new RankingMensal(mes);
        participacoes.somarPorAluno(mes.atDay(1).atStartOfDay(), mes.plusMonths(1).atDay(1).atStartOfDay())
                .forEach(ranking::incluir);
        return ranking;
    }

    private static PosicaoRankingResponse paraResponse(int posicao, Desempenho d, Map<Long, String> nomes) {
        return new PosicaoRankingResponse(posicao, d.alunoId(), nomes.get(d.alunoId()),
                d.topicos(), d.comentarios(), d.pontos());
    }

    private static ConflitoException jaFechado(YearMonth mes) {
        return new ConflitoException("O ranking de " + mes + " ja foi fechado.");
    }
}
