package com.example.grupo_5_gameeducation.treinamentos.api;

/** PENDENTE -> EM_ANDAMENTO -> CONCLUIDO ou FALHOU. */
public enum StatusTreinamento {
    PENDENTE,
    EM_ANDAMENTO,
    CONCLUIDO,
    FALHOU;

    public boolean isFinal() {
        return this == CONCLUIDO || this == FALHOU;
    }
}
