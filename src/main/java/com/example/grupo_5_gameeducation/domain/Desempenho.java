package com.example.grupo_5_gameeducation.domain;

import java.time.LocalDateTime;

/** O que um aluno fez no forum durante o mes. */
public record Desempenho(Long alunoId, long topicos, long comentarios, LocalDateTime primeiraParticipacao) {

    private static final int PONTOS_POR_TOPICO = 2;
    private static final int PONTOS_POR_COMENTARIO = 1;

    /** Uma unica participacao. */
    static Desempenho de(Long alunoId, TipoParticipacao tipo, LocalDateTime quando) {
        return tipo == TipoParticipacao.TOPICO
                ? new Desempenho(alunoId, 1, 0, quando)
                : new Desempenho(alunoId, 0, 1, quando);
    }

    public long pontos() {
        return topicos * PONTOS_POR_TOPICO + comentarios * PONTOS_POR_COMENTARIO;
    }

    Desempenho somar(Desempenho outro) {
        LocalDateTime maisAntiga = outro.primeiraParticipacao.isBefore(primeiraParticipacao)
                ? outro.primeiraParticipacao
                : primeiraParticipacao;
        return new Desempenho(alunoId, topicos + outro.topicos, comentarios + outro.comentarios, maisAntiga);
    }
}
