package com.example.grupo_5_gameeducation.domain;

import java.time.LocalDateTime;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * US2 - O aluno que mais escreve topicos e ajuda colegas com comentarios ganha 1 curso no fim do mes.
 */
public class RankingMensal {

    private final YearMonth mes;
    private final Map<Long, Desempenho> desempenhos = new HashMap<>();

    public RankingMensal(YearMonth mes) {
        this.mes = mes;
    }

    public void registrar(Long alunoId, TipoParticipacao tipo, LocalDateTime quando) {
        if (tipo == TipoParticipacao.TOPICO) {
            incluir(new Desempenho(alunoId, 1, 0, quando));
        } else {
            incluir(new Desempenho(alunoId, 0, 1, quando));
        }
    }

    /** Inclui totais ja somados (a consulta agregada do banco). */
    public void incluir(Desempenho parcial) {
        if (!YearMonth.from(parcial.primeiraParticipacao()).equals(mes)) {
            throw new IllegalArgumentException("Participacao fora do mes " + mes);
        }
        Desempenho atual = desempenhos.get(parcial.alunoId());
        if (atual == null) {
            desempenhos.put(parcial.alunoId(), parcial);
            return;
        }
        LocalDateTime primeira = atual.primeiraParticipacao();
        if (parcial.primeiraParticipacao().isBefore(primeira)) {
            primeira = parcial.primeiraParticipacao();
        }
        desempenhos.put(parcial.alunoId(), new Desempenho(
                parcial.alunoId(),
                atual.topicos() + parcial.topicos(),
                atual.comentarios() + parcial.comentarios(),
                primeira));
    }

    public List<Desempenho> classificacao() {
        List<Desempenho> lista = new ArrayList<>(desempenhos.values());
        lista.sort((a, b) -> {
            if (a.pontos() != b.pontos()) {
                return Long.compare(b.pontos(), a.pontos());
            }
            if (a.comentarios() != b.comentarios()) {
                return Long.compare(b.comentarios(), a.comentarios());
            }
            if (!a.primeiraParticipacao().equals(b.primeiraParticipacao())) {
                return a.primeiraParticipacao().compareTo(b.primeiraParticipacao());
            }
            return a.alunoId().compareTo(b.alunoId());
        });
        return lista;
    }

    public Optional<Desempenho> vencedor() {
        return classificacao().stream().findFirst();
    }
}
