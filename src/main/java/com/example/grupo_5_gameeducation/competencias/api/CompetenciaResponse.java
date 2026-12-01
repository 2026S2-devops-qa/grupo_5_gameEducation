package com.example.grupo_5_gameeducation.competencias.api;

import com.example.grupo_5_gameeducation.catalogo.api.Nivel;

public record CompetenciaResponse(Long colaboradorId, Nivel nivel, double confianca, int versaoModelo) {
}
