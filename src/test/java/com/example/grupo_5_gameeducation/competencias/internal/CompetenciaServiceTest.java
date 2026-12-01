package com.example.grupo_5_gameeducation.competencias.internal;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.example.grupo_5_gameeducation.catalogo.api.Area;
import com.example.grupo_5_gameeducation.catalogo.api.Nivel;
import com.example.grupo_5_gameeducation.colaboradores.api.ColaboradoresApi;
import com.example.grupo_5_gameeducation.colaboradores.api.PerfilColaborador;
import com.example.grupo_5_gameeducation.competencias.api.ClassificarCompetenciaRequest;
import com.example.grupo_5_gameeducation.competencias.api.CompetenciaResponse;
import com.example.grupo_5_gameeducation.competencias.internal.ClassificadorPort.Classificacao;
import com.example.grupo_5_gameeducation.competencias.internal.ClassificadorPort.DadosClassificacao;
import com.example.grupo_5_gameeducation.comum.erro.AcessoNegadoException;
import com.example.grupo_5_gameeducation.comum.erro.NaoEncontradoException;
import com.example.grupo_5_gameeducation.comum.erro.ServicoIndisponivelException;
import com.example.grupo_5_gameeducation.comum.identidade.Solicitante;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/** Caso de uso do RF02 com as portas mockadas: sem Spring, sem banco e sem ML. */
class CompetenciaServiceTest {

    private static final Solicitante ADMIN = Solicitante.dosHeaders("admin", "ADMIN", "");
    private static final Solicitante ANA = Solicitante.dosHeaders("ana", "COLABORADOR", "1");
    private static final ClassificarCompetenciaRequest NOTA = new ClassificarCompetenciaRequest(78.0);

    private final ColaboradoresApi colaboradores = mock(ColaboradoresApi.class);
    private final ClassificadorPort classificador = mock(ClassificadorPort.class);
    private final CompetenciaService service = new CompetenciaService(colaboradores, classificador);

    @BeforeEach
    void preparar() {
        when(colaboradores.buscarPerfil(1L)).thenReturn(new PerfilColaborador(1L, "Ana Souza", Area.QA, 3, 4, 8.1));
        when(classificador.classificar(any())).thenReturn(new Classificacao(Nivel.INTERMEDIARIO, 0.82, 3));
    }

    @Test
    @DisplayName("Manda perfil + nota para o classificador e devolve o contrato")
    void classifica() {
        CompetenciaResponse resposta = service.classificar(1L, NOTA, ANA);

        assertThat(resposta).isEqualTo(new CompetenciaResponse(1L, Nivel.INTERMEDIARIO, 0.82, 3));
        verify(classificador).classificar(new DadosClassificacao(3, 4, 8.1, 78.0));
    }

    @Test
    @DisplayName("ADMIN classifica qualquer colaborador")
    void adminClassifica() {
        assertThat(service.classificar(1L, NOTA, ADMIN).nivel()).isEqualTo(Nivel.INTERMEDIARIO);
    }

    @Test
    @DisplayName("Outro colaborador: 403 antes de buscar o perfil ou chamar o ML")
    void outroColaborador() {
        assertThatThrownBy(() -> service.classificar(2L, NOTA, ANA)).isInstanceOf(AcessoNegadoException.class);
        verifyNoInteractions(colaboradores, classificador);
    }

    @Test
    @DisplayName("Colaborador inexistente: 404 sem chamar o ML")
    void inexistente() {
        when(colaboradores.buscarPerfil(99L)).thenThrow(new NaoEncontradoException("Colaborador nao encontrado: 99"));

        assertThatThrownBy(() -> service.classificar(99L, NOTA, ADMIN)).isInstanceOf(NaoEncontradoException.class);
        verifyNoInteractions(classificador);
    }

    @Test
    @DisplayName("ML fora do ar: a indisponibilidade chega a quem chamou")
    void mlFora() {
        when(classificador.classificar(any())).thenThrow(new ServicoIndisponivelException("fora"));

        assertThatThrownBy(() -> service.classificar(1L, NOTA, ANA)).isInstanceOf(ServicoIndisponivelException.class);
    }
}
