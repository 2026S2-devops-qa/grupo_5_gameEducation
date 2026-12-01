package com.example.grupo_5_gameeducation.ranking.internal;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.LocalDateTime;
import java.time.YearMonth;

/** O mes e unico: nem duas requisicoes ao mesmo tempo fecham o mesmo mes duas vezes. */
@Entity
@Table(name = "fechamento_mensal")
class FechamentoMensalEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true, length = 7)
    private String mes;

    @Column(nullable = false)
    private Long vencedorAlunoId;

    @Column(nullable = false)
    private LocalDateTime fechadoEm;

    protected FechamentoMensalEntity() {
    }

    FechamentoMensalEntity(YearMonth mes, Long vencedorAlunoId, LocalDateTime fechadoEm) {
        this.mes = mes.toString();
        this.vencedorAlunoId = vencedorAlunoId;
        this.fechadoEm = fechadoEm;
    }
}
