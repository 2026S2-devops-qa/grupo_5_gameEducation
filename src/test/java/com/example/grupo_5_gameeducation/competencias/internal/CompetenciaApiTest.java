package com.example.grupo_5_gameeducation.competencias.internal;

import static org.hamcrest.Matchers.containsString;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.example.grupo_5_gameeducation.catalogo.api.Nivel;
import com.example.grupo_5_gameeducation.competencias.internal.ClassificadorPort.Classificacao;
import com.example.grupo_5_gameeducation.comum.erro.ServicoIndisponivelException;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

/** Testes HTTP do RF02, com os headers do gateway e o ML mockado na porta de saida. */
@SpringBootTest
@AutoConfigureMockMvc
class CompetenciaApiTest {

    @Autowired
    private MockMvc mvc;

    @MockitoBean
    private ClassificadorPort classificador;

    @Test
    @DisplayName("ana classifica a propria competencia: 200 no formato do contrato")
    void classifica() throws Exception {
        when(classificador.classificar(any())).thenReturn(new Classificacao(Nivel.INTERMEDIARIO, 0.82, 3));

        mvc.perform(avaliar(1, "{\"notaAvaliacao\":78}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.colaboradorId").value(1))
                .andExpect(jsonPath("$.nivel").value("INTERMEDIARIO"))
                .andExpect(jsonPath("$.confianca").value(0.82))
                .andExpect(jsonPath("$.versaoModelo").value(3));
    }

    @Test
    @DisplayName("ana na competencia do carlos da 403 {erro}")
    void outroColaborador() throws Exception {
        mvc.perform(avaliar(2, "{\"notaAvaliacao\":78}"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.erro").isNotEmpty());
    }

    @Test
    @DisplayName("Nota fora de 0 a 100 ou ausente da 400 com o campo")
    void notaInvalida() throws Exception {
        for (String corpo : new String[] {"{\"notaAvaliacao\":101}", "{\"notaAvaliacao\":-1}", "{}"}) {
            mvc.perform(avaliar(1, corpo))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.erro", containsString("notaAvaliacao")));
        }
    }

    @Test
    @DisplayName("ML fora: classificacao da 503 e o cadastro continua respondendo (RNF04)")
    void mlForaNaoDerrubaOCore() throws Exception {
        when(classificador.classificar(any()))
                .thenThrow(new ServicoIndisponivelException(MlRestClassificador.MENSAGEM_INDISPONIVEL));

        mvc.perform(avaliar(1, "{\"notaAvaliacao\":78}"))
                .andExpect(status().isServiceUnavailable())
                .andExpect(jsonPath("$.erro").value(MlRestClassificador.MENSAGEM_INDISPONIVEL));
        mvc.perform(comoAna(get("/api/colaboradores/1"))).andExpect(status().isOk());
        mvc.perform(comoAna(get("/api/cursos"))).andExpect(status().isOk());
    }

    private static MockHttpServletRequestBuilder avaliar(long id, String corpo) {
        return comoAna(post("/api/colaboradores/" + id + "/competencia"))
                .contentType(MediaType.APPLICATION_JSON).content(corpo);
    }

    private static MockHttpServletRequestBuilder comoAna(MockHttpServletRequestBuilder req) {
        return req.header("X-User-Id", "ana").header("X-User-Roles", "COLABORADOR").header("X-Colaborador-Id", "1");
    }
}
