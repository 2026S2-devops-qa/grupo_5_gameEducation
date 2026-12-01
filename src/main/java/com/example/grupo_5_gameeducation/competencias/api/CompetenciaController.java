package com.example.grupo_5_gameeducation.competencias.api;

import com.example.grupo_5_gameeducation.comum.identidade.Solicitante;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** Adaptador de entrada REST do RF02. Depende so do contrato {@link CompetenciasApi}. */
@RestController
@RequestMapping("/api/colaboradores/{id}/competencia")
@Tag(name = "Competencias", description = "RF02: classificacao do nivel de competencia com ML")
public class CompetenciaController {

    private final CompetenciasApi competencias;

    public CompetenciaController(CompetenciasApi competencias) {
        this.competencias = competencias;
    }

    @PostMapping
    @Operation(summary = "Classifica o nivel de competencia (ADMIN ou o proprio colaborador)")
    public CompetenciaResponse classificar(@PathVariable Long id,
            @Valid @RequestBody ClassificarCompetenciaRequest request, Solicitante solicitante) {
        return competencias.classificar(id, request, solicitante);
    }
}
