package com.example.grupo_5_gameeducation.ranking.api;

import com.example.grupo_5_gameeducation.domain.TipoParticipacao;
import java.time.LocalDateTime;

public record ParticipacaoResponse(Long id, Long alunoId, TipoParticipacao tipo, LocalDateTime registradaEm) {
}
