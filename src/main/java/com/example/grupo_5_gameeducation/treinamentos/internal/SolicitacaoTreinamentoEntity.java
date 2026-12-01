package com.example.grupo_5_gameeducation.treinamentos.internal;

import com.example.grupo_5_gameeducation.treinamentos.api.SolicitacaoResponse;
import com.example.grupo_5_gameeducation.treinamentos.api.StatusTreinamento;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;

@Entity
@Table(name = "solicitacao_treinamento")
class SolicitacaoTreinamentoEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 200)
    private String descricao;

    @Column(nullable = false)
    private int amostras;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private StatusTreinamento status;

    private Double acuracia;
    private Integer versaoModelo;
    private String mensagem;

    @Column(nullable = false)
    private String solicitadoPor;

    @Column(nullable = false)
    private Instant criadoEm;

    @Column(nullable = false)
    private Instant atualizadoEm;

    protected SolicitacaoTreinamentoEntity() {
    }

    SolicitacaoTreinamentoEntity(String descricao, int amostras, String solicitadoPor, Instant agora) {
        this.descricao = descricao;
        this.amostras = amostras;
        this.solicitadoPor = solicitadoPor;
        this.status = StatusTreinamento.PENDENTE;
        this.criadoEm = agora;
        this.atualizadoEm = agora;
    }

    /**
     * Aplica um status. A fila pode entregar a mesma mensagem mais de uma vez, entao quem ja
     * terminou nao muda mais.
     *
     * @return false se foi ignorado
     */
    boolean atualizar(StatusTreinamento novo, Double acuracia, Integer versaoModelo, String mensagem, Instant agora) {
        if (status.isFinal() || novo == StatusTreinamento.PENDENTE) {
            return false;
        }
        this.status = novo;
        this.acuracia = acuracia;
        this.versaoModelo = versaoModelo;
        this.mensagem = mensagem;
        this.atualizadoEm = agora;
        return true;
    }

    SolicitacaoResponse paraResponse() {
        return new SolicitacaoResponse(id, descricao, amostras, status, acuracia, versaoModelo, mensagem,
                solicitadoPor, criadoEm, atualizadoEm);
    }

    Long getId() {
        return id;
    }

    Instant getCriadoEm() {
        return criadoEm;
    }
}
