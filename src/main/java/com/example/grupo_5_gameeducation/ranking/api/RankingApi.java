package com.example.grupo_5_gameeducation.ranking.api;

import com.example.grupo_5_gameeducation.comum.identidade.Solicitante;
import java.time.YearMonth;
import java.util.List;

/** Contrato publico do modulo ranking (porta de entrada da arquitetura hexagonal). */
public interface RankingApi {

    /** @throws com.example.grupo_5_gameeducation.comum.erro.NaoEncontradoException aluno inexistente (404) */
    ParticipacaoResponse registrar(RegistrarParticipacaoRequest request);

    /** Os primeiros do mes. Mes null = mes atual. */
    List<PosicaoRankingResponse> classificacao(YearMonth mes, int top);

    /**
     * Fecha um mes ja encerrado e da o curso bonus ao vencedor, uma unica vez. So ADMIN.
     *
     * @throws com.example.grupo_5_gameeducation.comum.erro.AcessoNegadoException nao ADMIN (403)
     * @throws com.example.grupo_5_gameeducation.comum.erro.RequisicaoInvalidaException mes nao encerrado ou sem participacao (400)
     * @throws com.example.grupo_5_gameeducation.comum.erro.ConflitoException mes ja fechado (409)
     */
    FechamentoResponse fechar(YearMonth mes, Solicitante solicitante);
}
