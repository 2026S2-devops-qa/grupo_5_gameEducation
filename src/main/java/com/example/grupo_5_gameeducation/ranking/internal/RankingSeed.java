package com.example.grupo_5_gameeducation.ranking.internal;

import com.example.grupo_5_gameeducation.cursos.api.AlunoResponse;
import com.example.grupo_5_gameeducation.cursos.api.CriarAlunoRequest;
import com.example.grupo_5_gameeducation.cursos.api.CursosApi;
import com.example.grupo_5_gameeducation.domain.Plano;
import com.example.grupo_5_gameeducation.domain.TipoParticipacao;
import java.time.Clock;
import java.time.LocalDateTime;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * Seed do ranking: so roda sem participacoes. Cria o mes passado (para fechar) e o atual (para
 * a tela nao abrir vazia). No mes passado os dois primeiros empatam em pontos, e vence quem
 * comentou mais.
 */
@Component
@Order(3)
class RankingSeed implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(RankingSeed.class);
    private static final List<String> NOMES = List.of("Marina Alves", "Rafael Costa", "Juliana Dias");

    private final ParticipacaoRepository participacoes;
    private final CursosApi cursos;
    private final Clock relogio;

    RankingSeed(ParticipacaoRepository participacoes, CursosApi cursos, Clock relogio) {
        this.participacoes = participacoes;
        this.cursos = cursos;
        this.relogio = relogio;
    }

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        if (participacoes.count() > 0) {
            log.info("Seed do ranking ignorado: ja existem participacoes.");
            return;
        }
        List<Long> alunos = new ArrayList<>(cursos.listar().stream().map(AlunoResponse::id).sorted().limit(3).toList());
        while (alunos.size() < NOMES.size()) {
            alunos.add(cursos.criar(new CriarAlunoRequest(NOMES.get(alunos.size()), Plano.BASICO)).id());
        }
        YearMonth atual = YearMonth.now(relogio);
        LocalDateTime passado = atual.minusMonths(1).atDay(1).atStartOfDay();
        incluir(alunos.get(0), 4, 2, passado); // 10 pontos, 2 comentarios
        incluir(alunos.get(1), 2, 6, passado); // 10 pontos, 6 comentarios: vence no desempate
        incluir(alunos.get(2), 1, 3, passado); // 5 pontos
        incluir(alunos.get(0), 2, 1, atual.atDay(1).atStartOfDay());
        incluir(alunos.get(1), 1, 1, atual.atDay(1).atStartOfDay());
        incluir(alunos.get(2), 0, 2, atual.atDay(1).atStartOfDay());
        log.info("Seed do ranking: participacoes criadas em {} e {}.", atual.minusMonths(1), atual);
    }

    private void incluir(Long alunoId, int topicos, int comentarios, LocalDateTime quando) {
        for (int i = 0; i < topicos; i++) {
            participacoes.save(new ParticipacaoEntity(alunoId, TipoParticipacao.TOPICO, quando));
        }
        for (int i = 0; i < comentarios; i++) {
            participacoes.save(new ParticipacaoEntity(alunoId, TipoParticipacao.COMENTARIO, quando));
        }
    }
}
