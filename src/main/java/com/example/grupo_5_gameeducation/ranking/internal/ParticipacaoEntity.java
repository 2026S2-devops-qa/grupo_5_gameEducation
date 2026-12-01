package com.example.grupo_5_gameeducation.ranking.internal;

import com.example.grupo_5_gameeducation.domain.TipoParticipacao;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.Table;
import java.time.LocalDateTime;

/** O indice atende a consulta do ranking: filtra o mes e agrupa por aluno. */
@Entity
@Table(name = "participacao_forum",
        indexes = @Index(name = "idx_participacao_mes_aluno", columnList = "registrada_em, aluno_id"))
class ParticipacaoEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "aluno_id", nullable = false)
    private Long alunoId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private TipoParticipacao tipo;

    @Column(name = "registrada_em", nullable = false)
    private LocalDateTime registradaEm;

    protected ParticipacaoEntity() {
    }

    ParticipacaoEntity(Long alunoId, TipoParticipacao tipo, LocalDateTime registradaEm) {
        this.alunoId = alunoId;
        this.tipo = tipo;
        this.registradaEm = registradaEm;
    }

    Long getId() {
        return id;
    }
}
