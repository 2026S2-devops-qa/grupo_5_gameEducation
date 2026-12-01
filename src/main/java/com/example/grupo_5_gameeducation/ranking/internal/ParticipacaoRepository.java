package com.example.grupo_5_gameeducation.ranking.internal;

import com.example.grupo_5_gameeducation.domain.Desempenho;
import java.time.LocalDateTime;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

interface ParticipacaoRepository extends JpaRepository<ParticipacaoEntity, Long> {

    /** O banco soma: volta uma linha por aluno, e nao uma por participacao. */
    @Query("""
            select new com.example.grupo_5_gameeducation.domain.Desempenho(
                p.alunoId,
                sum(case when p.tipo = TOPICO then 1L else 0L end),
                sum(case when p.tipo = COMENTARIO then 1L else 0L end),
                min(p.registradaEm))
            from ParticipacaoEntity p
            where p.registradaEm >= :inicio and p.registradaEm < :fim
            group by p.alunoId
            """)
    List<Desempenho> somarPorAluno(LocalDateTime inicio, LocalDateTime fim);
}
