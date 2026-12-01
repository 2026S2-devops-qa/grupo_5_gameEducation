package com.example.grupo_5_gameeducation.domain;

import java.time.LocalDateTime;
import java.time.YearMonth;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * US2 - O aluno que mais escreve topicos e ajuda colegas com comentarios ganha 1 curso no fim do mes.
 */
public class RankingMensal {

    /** Mais pontos; no empate, quem ajudou mais colegas; depois, quem participou primeiro. */
    private static final Comparator<Desempenho> ORDEM_DO_RANKING = Comparator
            .comparingLong(Desempenho::pontos).reversed()
            .thenComparing(Comparator.comparingLong(Desempenho::comentarios).reversed())
            .thenComparing(Desempenho::primeiraParticipacao)
            .thenComparing(Desempenho::alunoId);

    private final YearMonth mes;
    private final Map<Long, Desempenho> desempenhoPorAluno = new HashMap<>();

    public RankingMensal(YearMonth mes) {
        this.mes = mes;
    }

    public void registrar(Long alunoId, TipoParticipacao tipo, LocalDateTime quando) {
        incluir(Desempenho.de(alunoId, tipo, quando));
    }

    /** Inclui totais ja somados (a consulta agregada do banco). */
    public void incluir(Desempenho parcial) {
        exigirMesDoRanking(parcial.primeiraParticipacao());
        desempenhoPorAluno.merge(parcial.alunoId(), parcial, Desempenho::somar);
    }

    public List<Desempenho> classificacao() {
        return desempenhoPorAluno.values().stream().sorted(ORDEM_DO_RANKING).toList();
    }

    public Optional<Desempenho> vencedor() {
        return classificacao().stream().findFirst();
    }

    private void exigirMesDoRanking(LocalDateTime quando) {
        if (!YearMonth.from(quando).equals(mes)) {
            throw new IllegalArgumentException("Participacao fora do mes " + mes);
        }
    }
}
