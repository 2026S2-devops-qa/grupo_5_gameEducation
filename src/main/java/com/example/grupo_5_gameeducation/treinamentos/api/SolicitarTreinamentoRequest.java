package com.example.grupo_5_gameeducation.treinamentos.api;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/** Os limites de amostras sao os mesmos do ml-service. */
public record SolicitarTreinamentoRequest(
        @NotBlank @Size(max = 200) String descricao,
        @NotNull @Min(200) @Max(50000) Integer amostras) {
}
