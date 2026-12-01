package com.example.grupo_5_gameeducation.treinamentos.api;

import java.time.Instant;

public record SolicitacaoResponse(
        Long id,
        String descricao,
        int amostras,
        StatusTreinamento status,
        Double acuracia,
        Integer versaoModelo,
        String mensagem,
        String solicitadoPor,
        Instant criadoEm,
        Instant atualizadoEm) {
}
