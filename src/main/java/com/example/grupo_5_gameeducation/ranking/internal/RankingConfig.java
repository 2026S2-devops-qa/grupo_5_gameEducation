package com.example.grupo_5_gameeducation.ranking.internal;

import java.time.Clock;
import java.time.ZoneId;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/** O mes do ranking vira no horario de Brasilia, e nao no UTC do container. */
@Configuration
class RankingConfig {

    @Bean
    Clock relogioDoRanking() {
        return Clock.system(ZoneId.of("America/Sao_Paulo"));
    }
}
