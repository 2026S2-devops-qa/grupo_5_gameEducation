package com.example.grupo_5_gameeducation.ranking.api;

import java.time.YearMonth;

public record FechamentoResponse(YearMonth mes, Long vencedorAlunoId, int cursosBonus) {
}
