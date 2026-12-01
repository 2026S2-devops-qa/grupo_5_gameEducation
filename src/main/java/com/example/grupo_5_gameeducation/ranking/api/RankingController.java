package com.example.grupo_5_gameeducation.ranking.api;

import com.example.grupo_5_gameeducation.comum.identidade.Solicitante;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.time.YearMonth;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/** Adaptador de entrada REST da US2. Depende so do contrato {@link RankingApi}. */
@RestController
@RequestMapping("/api/ranking")
@Tag(name = "Ranking", description = "US2: ranking mensal do forum e curso bonus para o vencedor")
public class RankingController {

    private final RankingApi ranking;

    public RankingController(RankingApi ranking) {
        this.ranking = ranking;
    }

    @PostMapping("/participacoes")
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Registra um topico (2 pontos) ou comentario (1 ponto) no mes atual")
    public ParticipacaoResponse registrar(@Valid @RequestBody RegistrarParticipacaoRequest request) {
        return ranking.registrar(request);
    }

    @GetMapping
    @Operation(summary = "Ranking do mes (AAAA-MM). Sem mes, usa o atual")
    public List<PosicaoRankingResponse> classificacao(
            @RequestParam(required = false) YearMonth mes,
            @RequestParam(defaultValue = "10") int top) {
        return ranking.classificacao(mes, top);
    }

    @PostMapping("/fechamentos/{mes}")
    @Operation(summary = "Fecha um mes encerrado e bonifica o vencedor (so ADMIN)")
    public FechamentoResponse fechar(@PathVariable YearMonth mes, Solicitante solicitante) {
        return ranking.fechar(mes, solicitante);
    }
}
