package com.example.grupo_5_gameeducation.ranking.internal;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.example.grupo_5_gameeducation.cursos.api.CriarAlunoRequest;
import com.example.grupo_5_gameeducation.cursos.api.CursosApi;
import com.example.grupo_5_gameeducation.domain.Plano;
import com.example.grupo_5_gameeducation.domain.TipoParticipacao;
import java.time.Clock;
import java.time.LocalDateTime;
import java.time.YearMonth;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.transaction.annotation.Transactional;

/** Rotas do ranking com o banco (H2) e o modulo cursos de verdade. */
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class RankingApiTest {

    @Autowired
    private MockMvc mvc;
    @Autowired
    private ParticipacaoRepository participacoes;
    @Autowired
    private FechamentoMensalRepository fechamentos;
    @Autowired
    private CursosApi cursos;
    @Autowired
    private Clock relogio;

    private Long ana;
    private Long bia;
    private YearMonth passado;

    @BeforeEach
    void preparar() {
        participacoes.deleteAll();
        fechamentos.deleteAll();
        ana = cursos.criar(new CriarAlunoRequest("Ana", Plano.BASICO)).id();
        bia = cursos.criar(new CriarAlunoRequest("Bia", Plano.BASICO)).id();
        passado = YearMonth.now(relogio).minusMonths(1);
    }

    @Test
    @DisplayName("Participacao registrada aparece no ranking do mes atual")
    void registraEClassifica() throws Exception {
        mvc.perform(participar(ana, "COMENTARIO")).andExpect(status().isCreated());
        mvc.perform(participar(bia, "TOPICO")).andExpect(status().isCreated())
                .andExpect(jsonPath("$.alunoId").value(bia));

        mvc.perform(get("/api/ranking")).andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(2)))
                .andExpect(jsonPath("$[0].posicao").value(1))
                .andExpect(jsonPath("$[0].nome").value("Bia"))
                .andExpect(jsonPath("$[0].topicos").value(1))
                .andExpect(jsonPath("$[0].pontos").value(2))
                .andExpect(jsonPath("$[1].comentarios").value(1));
    }

    @Test
    @DisplayName("O mes inclui o primeiro e o ultimo instante, e nada dos meses vizinhos")
    void limitesDoMes() throws Exception {
        LocalDateTime inicio = passado.atDay(1).atStartOfDay();
        LocalDateTime fim = passado.atEndOfMonth().atTime(23, 59, 59);
        gravar(ana, TipoParticipacao.TOPICO, inicio);
        gravar(ana, TipoParticipacao.TOPICO, fim);
        gravar(ana, TipoParticipacao.TOPICO, inicio.minusSeconds(1));
        gravar(ana, TipoParticipacao.TOPICO, fim.plusSeconds(1));

        mvc.perform(get("/api/ranking").param("mes", passado.toString()))
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].topicos").value(2));
    }

    @Test
    @DisplayName("Fechar o mes da 1 curso ao vencedor, e fechar de novo da 409 sem bonificar")
    void fechaUmaVez() throws Exception {
        gravar(ana, TipoParticipacao.TOPICO, passado.atDay(2).atStartOfDay());

        mvc.perform(fechar(passado, "ADMIN")).andExpect(status().isOk())
                .andExpect(jsonPath("$.mes").value(passado.toString()))
                .andExpect(jsonPath("$.vencedorAlunoId").value(ana))
                .andExpect(jsonPath("$.cursosBonus").value(1));
        mvc.perform(fechar(passado, "ADMIN")).andExpect(status().isConflict())
                .andExpect(jsonPath("$.erro", containsString("ja foi fechado")));

        assertThat(cursos.buscarPorId(ana).cursosLiberados()).isEqualTo(1);
        assertThat(cursos.buscarPorId(bia).cursosLiberados()).isZero();
    }

    @Test
    @DisplayName("COLABORADOR recebe 403 ao fechar, e o mes atual da 400")
    void fechamentoRecusado() throws Exception {
        mvc.perform(fechar(passado, "COLABORADOR")).andExpect(status().isForbidden());
        mvc.perform(fechar(passado.plusMonths(1), "ADMIN")).andExpect(status().isBadRequest());
    }

    @Test
    @DisplayName("Entradas invalidas: aluno inexistente 404, tipo, mes e top 400")
    void entradasInvalidas() throws Exception {
        mvc.perform(participar(999_999L, "TOPICO")).andExpect(status().isNotFound());
        mvc.perform(participar(ana, "CURTIDA")).andExpect(status().isBadRequest());
        mvc.perform(get("/api/ranking").param("mes", "2026-13")).andExpect(status().isBadRequest());
        mvc.perform(get("/api/ranking").param("top", "0")).andExpect(status().isBadRequest());
    }

    private void gravar(Long alunoId, TipoParticipacao tipo, LocalDateTime quando) {
        participacoes.save(new ParticipacaoEntity(alunoId, tipo, quando));
    }

    private static MockHttpServletRequestBuilder participar(Long alunoId, String tipo) {
        return post("/api/ranking/participacoes").contentType(MediaType.APPLICATION_JSON)
                .content("{\"alunoId\":" + alunoId + ",\"tipo\":\"" + tipo + "\"}");
    }

    private static MockHttpServletRequestBuilder fechar(YearMonth mes, String papel) {
        return post("/api/ranking/fechamentos/" + mes).header("X-User-Id", "x").header("X-User-Roles", papel);
    }
}
