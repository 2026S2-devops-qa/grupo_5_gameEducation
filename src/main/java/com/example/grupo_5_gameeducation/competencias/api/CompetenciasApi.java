package com.example.grupo_5_gameeducation.competencias.api;

import com.example.grupo_5_gameeducation.comum.identidade.Solicitante;

/** Contrato publico do modulo competencias (porta de entrada da arquitetura hexagonal). */
public interface CompetenciasApi {

    /**
     * Classifica o nivel de competencia do colaborador (RF02). So ADMIN ou o proprio colaborador.
     *
     * @throws com.example.grupo_5_gameeducation.comum.erro.AcessoNegadoException outro colaborador (403)
     * @throws com.example.grupo_5_gameeducation.comum.erro.NaoEncontradoException se nao existir (404)
     * @throws com.example.grupo_5_gameeducation.comum.erro.ServicoIndisponivelException ml-service fora do ar (503)
     */
    CompetenciaResponse classificar(Long colaboradorId, ClassificarCompetenciaRequest request, Solicitante solicitante);
}
