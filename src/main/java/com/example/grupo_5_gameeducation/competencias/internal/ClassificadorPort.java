package com.example.grupo_5_gameeducation.competencias.internal;

import com.example.grupo_5_gameeducation.catalogo.api.Nivel;

/**
 * Porta de saida (hexagonal): o que o servico precisa do modelo de ML. O servico nao sabe que
 * do outro lado existe um FastAPI; quem sabe e o adaptador {@link MlRestClassificador}.
 */
interface ClassificadorPort {

    /**
     * @throws com.example.grupo_5_gameeducation.comum.erro.ServicoIndisponivelException se o classificador estiver fora
     */
    Classificacao classificar(DadosClassificacao dados);

    /** So o que o modelo usa: nome, email e id do colaborador nao saem do Core (RNF03). */
    record DadosClassificacao(int anosExperiencia, int cursosConcluidos, double mediaNotas, double notaAvaliacao) {
    }

    record Classificacao(Nivel nivel, double confianca, int versaoModelo) {
    }
}
