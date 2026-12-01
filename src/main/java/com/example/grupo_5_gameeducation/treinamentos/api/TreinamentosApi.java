package com.example.grupo_5_gameeducation.treinamentos.api;

import com.example.grupo_5_gameeducation.comum.identidade.Solicitante;
import java.util.List;

/** Contrato publico do modulo treinamentos (porta de entrada da arquitetura hexagonal). */
public interface TreinamentosApi {

    /**
     * Aceita o pedido mesmo com o ml-service fora do ar (RNF02). So ADMIN.
     *
     * @throws com.example.grupo_5_gameeducation.comum.erro.AcessoNegadoException nao ADMIN (403)
     * @throws com.example.grupo_5_gameeducation.comum.erro.ServicoIndisponivelException RabbitMQ fora do ar (503)
     */
    SolicitacaoResponse solicitar(SolicitarTreinamentoRequest request, Solicitante solicitante);

    /** As mais recentes primeiro. */
    List<SolicitacaoResponse> listar();

    /** @throws com.example.grupo_5_gameeducation.comum.erro.NaoEncontradoException se nao existir (404) */
    SolicitacaoResponse buscar(Long id);
}
