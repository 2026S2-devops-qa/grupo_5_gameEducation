package com.example.grupo_5_gameeducation.treinamentos.internal;

import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

interface SolicitacaoTreinamentoRepository extends JpaRepository<SolicitacaoTreinamentoEntity, Long> {

    List<SolicitacaoTreinamentoEntity> findAllByOrderByIdDesc();
}
