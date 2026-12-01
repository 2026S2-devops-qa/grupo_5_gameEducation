package com.example.grupo_5_gameeducation.treinamentos.internal;

import com.example.grupo_5_gameeducation.comum.erro.ServicoIndisponivelException;
import com.example.grupo_5_gameeducation.treinamentos.internal.config.RabbitConfig;
import org.springframework.amqp.AmqpException;
import org.springframework.amqp.core.MessageDeliveryMode;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.stereotype.Component;

/**
 * Adaptador de saida: implementa {@link PublicadorTreinamentoPort} com RabbitMQ. A mensagem e
 * persistente, e o metodo so retorna depois de o RabbitMQ confirmar que guardou (publisher confirm).
 */
@Component
class RabbitPublicadorTreinamento implements PublicadorTreinamentoPort {

    static final String MENSAGEM_INDISPONIVEL = "Servico de mensageria indisponivel";
    private static final long CONFIRMACAO_MS = 3000;

    private final RabbitTemplate rabbit;

    RabbitPublicadorTreinamento(RabbitTemplate rabbit) {
        this.rabbit = rabbit;
    }

    @Override
    public void publicar(PedidoTreinamento pedido) {
        try {
            rabbit.invoke(canal -> {
                canal.convertAndSend(RabbitConfig.EXCHANGE, RabbitConfig.ROTA_PEDIDO, pedido, mensagem -> {
                    mensagem.getMessageProperties().setDeliveryMode(MessageDeliveryMode.PERSISTENT);
                    return mensagem;
                });
                canal.waitForConfirmsOrDie(CONFIRMACAO_MS);
                return null;
            });
        } catch (AmqpException e) {
            throw new ServicoIndisponivelException(MENSAGEM_INDISPONIVEL, e);
        }
    }
}
