package com.example.grupo_5_gameeducation.treinamentos.internal;

import java.time.Instant;

/** Porta de saida (hexagonal): como o pedido chega a quem treina. O servico nao conhece o RabbitMQ. */
interface PublicadorTreinamentoPort {

    /**
     * @throws com.example.grupo_5_gameeducation.comum.erro.ServicoIndisponivelException se a mensageria nao aceitar o pedido
     */
    void publicar(PedidoTreinamento pedido);

    /** Mensagem da fila ml.treinamento.solicitado (plano, secao 5.5). */
    record PedidoTreinamento(Long solicitacaoId, int amostras, String solicitadoPor, Instant criadoEm) {
    }
}
