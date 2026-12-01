package com.example.grupo_5_gameeducation.ranking.api;

public record PosicaoRankingResponse(
        int posicao,
        Long alunoId,
        String nome,
        long topicos,
        long comentarios,
        long pontos) {
}
