package com.example.grupo_5_gameeducation.competencias.api;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;

/** Nota da avaliacao de competencia, de 0 a 100. O resto do perfil vem do modulo colaboradores. */
public record ClassificarCompetenciaRequest(
        @NotNull @DecimalMin("0.0") @DecimalMax("100.0") Double notaAvaliacao) {
}
