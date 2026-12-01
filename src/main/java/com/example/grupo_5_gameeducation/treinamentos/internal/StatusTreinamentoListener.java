package com.example.grupo_5_gameeducation.treinamentos.internal;

import com.example.grupo_5_gameeducation.treinamentos.api.StatusTreinamento;
import com.example.grupo_5_gameeducation.treinamentos.internal.config.RabbitConfig;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.stereotype.Component;

/** Adaptador de entrada: recebe o andamento publicado pelo ml-service. */
@Component
class StatusTreinamentoListener {

    private static final Logger log = LoggerFactory.getLogger(StatusTreinamentoListener.class);

    private final TreinamentoService service;

    StatusTreinamentoListener(TreinamentoService service) {
        this.service = service;
    }

    @RabbitListener(queues = RabbitConfig.FILA_STATUS)
    void receber(StatusRecebido recebido) {
        if (recebido.solicitacaoId() == null || recebido.status() == null) {
            log.warn("Status fora do contrato ignorado: {}", recebido);
            return;
        }
        service.aplicarStatus(recebido.solicitacaoId(), recebido.status(), recebido.acuracia(),
                recebido.versaoModelo(), recebido.mensagem());
    }

    /** Mensagem da fila ml.treinamento.status (plano, secao 5.5). */
    record StatusRecebido(Long solicitacaoId, StatusTreinamento status, Double acuracia, Integer versaoModelo,
            String mensagem) {
    }
}
