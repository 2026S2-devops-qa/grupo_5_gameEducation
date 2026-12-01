package com.example.grupo_5_gameeducation.competencias.internal;

import com.example.grupo_5_gameeducation.colaboradores.api.ColaboradoresApi;
import com.example.grupo_5_gameeducation.colaboradores.api.PerfilColaborador;
import com.example.grupo_5_gameeducation.competencias.api.ClassificarCompetenciaRequest;
import com.example.grupo_5_gameeducation.competencias.api.CompetenciaResponse;
import com.example.grupo_5_gameeducation.competencias.api.CompetenciasApi;
import com.example.grupo_5_gameeducation.competencias.internal.ClassificadorPort.Classificacao;
import com.example.grupo_5_gameeducation.competencias.internal.ClassificadorPort.DadosClassificacao;
import com.example.grupo_5_gameeducation.comum.erro.AcessoNegadoException;
import com.example.grupo_5_gameeducation.comum.identidade.Solicitante;
import org.springframework.stereotype.Service;

/**
 * Servico de aplicacao do RF02: junta o perfil (contrato publico de colaboradores) com a nota e
 * pede a classificacao pela porta de saida.
 *
 * Sem @Transactional de proposito: a conexao com o banco nao fica presa durante a chamada ao ML (RNF01).
 */
@Service
class CompetenciaService implements CompetenciasApi {

    private final ColaboradoresApi colaboradores;
    private final ClassificadorPort classificador;

    CompetenciaService(ColaboradoresApi colaboradores, ClassificadorPort classificador) {
        this.colaboradores = colaboradores;
        this.classificador = classificador;
    }

    @Override
    public CompetenciaResponse classificar(Long colaboradorId, ClassificarCompetenciaRequest request,
            Solicitante solicitante) {
        // Antes de buscar: quem nao pode ver recebe 403 mesmo em id inexistente (igual ao RF01).
        if (!solicitante.podeAcessarColaborador(colaboradorId)) {
            throw new AcessoNegadoException("Voce so pode classificar a sua propria competencia.");
        }
        PerfilColaborador perfil = colaboradores.buscarPerfil(colaboradorId);
        Classificacao resultado = classificador.classificar(new DadosClassificacao(
                perfil.anosExperiencia(), perfil.cursosConcluidos(), perfil.mediaNotas(), request.notaAvaliacao()));
        return new CompetenciaResponse(colaboradorId, resultado.nivel(), resultado.confianca(),
                resultado.versaoModelo());
    }
}
