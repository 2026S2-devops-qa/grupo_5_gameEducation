package com.example.grupo_5_gameeducation.treinamentos.api;

import com.example.grupo_5_gameeducation.comum.identidade.Solicitante;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/** Adaptador de entrada REST do RF05. Depende so do contrato {@link TreinamentosApi}. */
@RestController
@RequestMapping("/api/treinamentos")
@Tag(name = "Treinamentos", description = "RF05: solicitacao e acompanhamento do treino do modelo")
public class TreinamentoController {

    private final TreinamentosApi treinamentos;

    public TreinamentoController(TreinamentosApi treinamentos) {
        this.treinamentos = treinamentos;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.ACCEPTED)
    @Operation(summary = "Solicita um treinamento (so ADMIN). Responde 202 sem esperar o ML")
    public SolicitacaoResponse solicitar(@Valid @RequestBody SolicitarTreinamentoRequest request,
            Solicitante solicitante) {
        return treinamentos.solicitar(request, solicitante);
    }

    @GetMapping
    @Operation(summary = "Lista as solicitacoes, as mais recentes primeiro")
    public List<SolicitacaoResponse> listar() {
        return treinamentos.listar();
    }

    @GetMapping("/{id}")
    @Operation(summary = "Acompanha uma solicitacao")
    public SolicitacaoResponse buscar(@PathVariable Long id) {
        return treinamentos.buscar(id);
    }
}
