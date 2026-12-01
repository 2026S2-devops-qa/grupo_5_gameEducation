package com.example.grupo_5_gameeducation.treinamentos.internal.config;

import org.springframework.amqp.core.Binding;
import org.springframework.amqp.core.BindingBuilder;
import org.springframework.amqp.core.Declarables;
import org.springframework.amqp.core.DirectExchange;
import org.springframework.amqp.core.Queue;
import org.springframework.amqp.core.QueueBuilder;
import org.springframework.amqp.support.converter.JacksonJsonMessageConverter;
import org.springframework.amqp.support.converter.MessageConverter;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Filas do treinamento (plano, secao 5.5). O ml-service declara exatamente o mesmo
 * (rabbit_consumer.py), entao tanto faz quem sobe primeiro.
 */
@Configuration
public class RabbitConfig {

    public static final String EXCHANGE = "ml.treinamento";
    public static final String FILA_PEDIDOS = "ml.treinamento.solicitado";
    public static final String FILA_DLQ = "ml.treinamento.solicitado.dlq";
    public static final String FILA_STATUS = "ml.treinamento.status";
    public static final String ROTA_PEDIDO = "solicitado";
    public static final String ROTA_STATUS = "status";

    @Bean
    Declarables filasDoTreinamento() {
        DirectExchange exchange = new DirectExchange(EXCHANGE, true, false);
        Queue pedidos = QueueBuilder.durable(FILA_PEDIDOS)
                .deadLetterExchange("")
                .deadLetterRoutingKey(FILA_DLQ)
                .build();
        Queue dlq = QueueBuilder.durable(FILA_DLQ).build();
        Queue status = QueueBuilder.durable(FILA_STATUS).build();
        Binding rotaPedido = BindingBuilder.bind(pedidos).to(exchange).with(ROTA_PEDIDO);
        Binding rotaStatus = BindingBuilder.bind(status).to(exchange).with(ROTA_STATUS);
        return new Declarables(exchange, dlq, pedidos, status, rotaPedido, rotaStatus);
    }

    @Bean
    MessageConverter conversorJson() {
        return new JacksonJsonMessageConverter();
    }
}
