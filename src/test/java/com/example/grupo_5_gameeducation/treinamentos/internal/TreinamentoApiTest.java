package com.example.grupo_5_gameeducation.treinamentos.internal;

import static org.hamcrest.Matchers.containsString;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.amqp.AmqpConnectException;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

/** Testes HTTP do RF05 com o RabbitTemplate mockado (o adaptador real e usado). */
@SpringBootTest
@AutoConfigureMockMvc
class TreinamentoApiTest {

    private static final String CORPO = "{\"descricao\":\"retreino\",\"amostras\":2000}";

    @Autowired
    private MockMvc mvc;

    @Autowired
    private SolicitacaoTreinamentoRepository repository;

    @MockitoBean
    private RabbitTemplate rabbit;

    @AfterEach
    void limpar() {
        repository.deleteAll();
    }

    @Test
    @DisplayName("POST do ADMIN responde 202 PENDENTE e publica no RabbitMQ")
    void aceita() throws Exception {
        mvc.perform(pedir("ADMIN", CORPO))
                .andExpect(status().isAccepted())
                .andExpect(jsonPath("$.id").isNumber())
                .andExpect(jsonPath("$.status").value("PENDENTE"))
                .andExpect(jsonPath("$.solicitadoPor").value("admin"))
                .andExpect(jsonPath("$.criadoEm", containsString("T")));
        verify(rabbit).invoke(any());
        mvc.perform(get("/api/treinamentos")).andExpect(status().isOk())
                .andExpect(jsonPath("$[0].status").value("PENDENTE"));
    }

    @Test
    @DisplayName("COLABORADOR recebe 403")
    void colaborador() throws Exception {
        mvc.perform(pedir("COLABORADOR", CORPO)).andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("Amostras fora da faixa ou descricao vazia da 400")
    void invalido() throws Exception {
        mvc.perform(pedir("ADMIN", "{\"descricao\":\"\",\"amostras\":10}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.erro", containsString("amostras")))
                .andExpect(jsonPath("$.erro", containsString("descricao")));
    }

    @Test
    @DisplayName("RabbitMQ fora da 503 com mensagem clara")
    void rabbitFora() throws Exception {
        when(rabbit.invoke(any())).thenThrow(new AmqpConnectException(new java.net.ConnectException("x")));
        mvc.perform(pedir("ADMIN", CORPO))
                .andExpect(status().isServiceUnavailable())
                .andExpect(jsonPath("$.erro").value(RabbitPublicadorTreinamento.MENSAGEM_INDISPONIVEL));
    }

    @Test
    @DisplayName("Id inexistente da 404")
    void inexistente() throws Exception {
        mvc.perform(get("/api/treinamentos/999999")).andExpect(status().isNotFound());
    }

    private static MockHttpServletRequestBuilder pedir(String papel, String corpo) {
        return post("/api/treinamentos").header("X-User-Id", papel.equals("ADMIN") ? "admin" : "ana")
                .header("X-User-Roles", papel).contentType(MediaType.APPLICATION_JSON).content(corpo);
    }
}
