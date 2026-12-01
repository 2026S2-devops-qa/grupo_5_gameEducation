package com.example.grupo_5_gameeducation.ranking.internal;

import org.springframework.data.jpa.repository.JpaRepository;

interface FechamentoMensalRepository extends JpaRepository<FechamentoMensalEntity, Long> {

    boolean existsByMes(String mes);
}
