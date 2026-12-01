package com.example.grupo_5_gameeducation.domain;

import java.time.LocalDateTime;
import java.time.YearMonth;
import java.util.List;
import java.util.Optional;

/**
 * US2 - O aluno que mais escreve topicos e ajuda colegas com comentarios ganha 1 curso no fim do mes.
 */
public class RankingMensal {

    private final YearMonth mes;

    public RankingMensal(YearMonth mes) {
        this.mes = mes;
    }

    public void registrar(Long alunoId, TipoParticipacao tipo, LocalDateTime quando) {
        throw new UnsupportedOperationException("ranking ainda nao implementado");
    }

    /** Inclui totais ja somados (a consulta agregada do banco). */
    public void incluir(Desempenho parcial) {
        throw new UnsupportedOperationException("ranking ainda nao implementado");
    }

    public List<Desempenho> classificacao() {
        throw new UnsupportedOperationException("ranking ainda nao implementado");
    }

    public Optional<Desempenho> vencedor() {
        throw new UnsupportedOperationException("ranking ainda nao implementado");
    }
}
