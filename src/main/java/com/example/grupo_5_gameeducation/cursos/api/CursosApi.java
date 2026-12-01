package com.example.grupo_5_gameeducation.cursos.api;

import java.util.Collection;
import java.util.List;
import java.util.Map;

/**
 * Contrato publico do modulo cursos (porta de entrada da arquitetura hexagonal).
 *
 * O {@link AlunoController} depende so desta interface, e nao do cursos.internal: e a correcao
 * do ponto do feedback da AC2 ("dependencia entre o contrato publico e a implementacao interna").
 * Outros modulos tambem usam so esta interface (ex.: o ranking chama o bonificar).
 */
public interface CursosApi {

    AlunoResponse criar(CriarAlunoRequest request);

    List<AlunoResponse> listar();

    /** @throws com.example.grupo_5_gameeducation.comum.erro.NaoEncontradoException se nao existir (404) */
    AlunoResponse buscarPorId(Long id);

    /**
     * Registra a conclusao de um curso e aplica a regra da US1. O curso precisa existir no
     * catalogo (validado pelo contrato publico do modulo catalogo).
     *
     * @throws com.example.grupo_5_gameeducation.comum.erro.RequisicaoInvalidaException curso fora do catalogo (400)
     */
    AlunoResponse concluirCurso(Long id, ConcluirCursoRequest request);

    /** Nomes dos alunos em uma consulta so. Id que nao existe fica de fora do mapa. */
    Map<Long, String> nomesPorId(Collection<Long> ids);

    /**
     * Da cursos liberados ao aluno (ex.: vencedor do ranking).
     *
     * @throws com.example.grupo_5_gameeducation.comum.erro.NaoEncontradoException se nao existir (404)
     */
    void bonificar(Long alunoId, int quantidade, String motivo);
}
