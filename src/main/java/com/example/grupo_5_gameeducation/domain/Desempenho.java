package com.example.grupo_5_gameeducation.domain;

import java.time.LocalDateTime;

/** O que um aluno fez no forum durante o mes. */
public record Desempenho(Long alunoId, long topicos, long comentarios, LocalDateTime primeiraParticipacao) {

    public long pontos() {
        throw new UnsupportedOperationException("pontuacao ainda nao implementada");
    }
}
