package com.example.grupo_5_gameeducation.ranking.api;

import com.example.grupo_5_gameeducation.domain.TipoParticipacao;
import jakarta.validation.constraints.NotNull;

public record RegistrarParticipacaoRequest(
        @NotNull Long alunoId,
        @NotNull TipoParticipacao tipo) {
}
