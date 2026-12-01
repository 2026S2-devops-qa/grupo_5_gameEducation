package com.example.grupo_5_gameeducation.treinamentos.internal;

import com.example.grupo_5_gameeducation.comum.erro.AcessoNegadoException;
import com.example.grupo_5_gameeducation.comum.erro.NaoEncontradoException;
import com.example.grupo_5_gameeducation.comum.erro.ServicoIndisponivelException;
import com.example.grupo_5_gameeducation.comum.identidade.Solicitante;
import com.example.grupo_5_gameeducation.treinamentos.api.SolicitacaoResponse;
import com.example.grupo_5_gameeducation.treinamentos.api.SolicitarTreinamentoRequest;
import com.example.grupo_5_gameeducation.treinamentos.api.StatusTreinamento;
import com.example.grupo_5_gameeducation.treinamentos.api.TreinamentosApi;
import com.example.grupo_5_gameeducation.treinamentos.internal.PublicadorTreinamentoPort.PedidoTreinamento;
import java.time.Instant;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Servico de aplicacao do RF05: registra o pedido, publica na fila e aplica os status que voltam. */
@Service
class TreinamentoService implements TreinamentosApi {

    private static final Logger log = LoggerFactory.getLogger(TreinamentoService.class);

    private final SolicitacaoTreinamentoRepository repository;
    private final PublicadorTreinamentoPort publicador;

    TreinamentoService(SolicitacaoTreinamentoRepository repository, PublicadorTreinamentoPort publicador) {
        this.repository = repository;
        this.publicador = publicador;
    }

    /**
     * Sem @Transactional de proposito: o pedido precisa estar commitado ANTES de publicar, senao o
     * status do ML pode chegar antes de o registro existir no banco.
     */
    @Override
    public SolicitacaoResponse solicitar(SolicitarTreinamentoRequest request, Solicitante solicitante) {
        // Defesa em profundidade: o gateway ja barra, mas o Core confere de novo.
        if (!solicitante.isAdmin()) {
            throw new AcessoNegadoException("Apenas ADMIN pode solicitar treinamentos.");
        }
        SolicitacaoTreinamentoEntity nova = repository.save(new SolicitacaoTreinamentoEntity(
                request.descricao().trim(), request.amostras(), solicitante.login(), Instant.now()));
        try {
            publicador.publicar(new PedidoTreinamento(
                    nova.getId(), request.amostras(), solicitante.login(), nova.getCriadoEm()));
        } catch (ServicoIndisponivelException e) {
            nova.atualizar(StatusTreinamento.FALHOU, null, null, e.getMessage(), Instant.now());
            repository.save(nova);
            throw e;
        }
        return nova.paraResponse();
    }

    @Override
    @Transactional(readOnly = true)
    public List<SolicitacaoResponse> listar() {
        return repository.findAllByOrderByIdDesc().stream()
                .map(SolicitacaoTreinamentoEntity::paraResponse)
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public SolicitacaoResponse buscar(Long id) {
        return repository.findById(id)
                .map(SolicitacaoTreinamentoEntity::paraResponse)
                .orElseThrow(() -> new NaoEncontradoException("Solicitacao de treinamento nao encontrada: " + id));
    }

    /** Status vindo do ML. Id desconhecido ou status atrasado e ignorado: reprocessar nao resolveria. */
    @Transactional
    public void aplicarStatus(Long id, StatusTreinamento status, Double acuracia, Integer versaoModelo,
            String mensagem) {
        repository.findById(id).ifPresentOrElse(
                solicitacao -> {
                    if (!solicitacao.atualizar(status, acuracia, versaoModelo, mensagem, Instant.now())) {
                        log.info("Status {} ignorado na solicitacao {}", status, id);
                    }
                },
                () -> log.warn("Status {} de solicitacao desconhecida: {}", status, id));
    }
}
