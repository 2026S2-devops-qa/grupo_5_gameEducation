package com.example.grupo_5_gameeducation.treinamentos.internal;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;

import com.example.grupo_5_gameeducation.comum.erro.AcessoNegadoException;
import com.example.grupo_5_gameeducation.comum.erro.NaoEncontradoException;
import com.example.grupo_5_gameeducation.comum.erro.ServicoIndisponivelException;
import com.example.grupo_5_gameeducation.comum.identidade.Solicitante;
import com.example.grupo_5_gameeducation.treinamentos.api.SolicitacaoResponse;
import com.example.grupo_5_gameeducation.treinamentos.api.SolicitarTreinamentoRequest;
import com.example.grupo_5_gameeducation.treinamentos.api.StatusTreinamento;
import com.example.grupo_5_gameeducation.treinamentos.internal.PublicadorTreinamentoPort.PedidoTreinamento;
import com.example.grupo_5_gameeducation.treinamentos.internal.StatusTreinamentoListener.StatusRecebido;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

/** RF05 com banco H2 e a porta de publicacao mockada (sem RabbitMQ). */
@SpringBootTest
class TreinamentoServiceTest {

    private static final Solicitante ADMIN = Solicitante.dosHeaders("admin", "ADMIN", "");
    private static final Solicitante ANA = Solicitante.dosHeaders("ana", "COLABORADOR", "1");
    private static final SolicitarTreinamentoRequest PEDIDO = new SolicitarTreinamentoRequest(" retreino ", 2000);

    @Autowired
    private TreinamentoService service;

    @Autowired
    private StatusTreinamentoListener listener;

    @Autowired
    private SolicitacaoTreinamentoRepository repository;

    @MockitoBean
    private PublicadorTreinamentoPort publicador;

    @AfterEach
    void limpar() {
        repository.deleteAll();
    }

    @Test
    @DisplayName("Pedido fica PENDENTE e e publicado")
    void solicita() {
        SolicitacaoResponse nova = service.solicitar(PEDIDO, ADMIN);

        assertThat(nova.status()).isEqualTo(StatusTreinamento.PENDENTE);
        assertThat(nova.descricao()).isEqualTo("retreino");
        verify(publicador).publicar(new PedidoTreinamento(nova.id(), 2000, "admin", nova.criadoEm()));
    }

    @Test
    @DisplayName("O registro ja existe no banco quando a mensagem e publicada")
    void salvaAntesDePublicar() {
        AtomicReference<StatusTreinamento> visto = new AtomicReference<>();
        doAnswer(chamada -> {
            PedidoTreinamento pedido = chamada.getArgument(0);
            Thread outra = new Thread(() -> visto.set(service.buscar(pedido.solicitacaoId()).status()));
            outra.start();
            outra.join();
            return null;
        }).when(publicador).publicar(any());

        service.solicitar(PEDIDO, ADMIN);

        assertThat(visto.get()).isEqualTo(StatusTreinamento.PENDENTE);
    }

    @Test
    @DisplayName("COLABORADOR nao solicita: 403 sem publicar")
    void soAdmin() {
        assertThatThrownBy(() -> service.solicitar(PEDIDO, ANA)).isInstanceOf(AcessoNegadoException.class);
        verifyNoInteractions(publicador);
        assertThat(service.listar()).isEmpty();
    }

    @Test
    @DisplayName("RabbitMQ fora: 503 e a solicitacao fica FALHOU, e nao PENDENTE para sempre")
    void rabbitFora() {
        doThrow(new ServicoIndisponivelException("fora")).when(publicador).publicar(any());

        assertThatThrownBy(() -> service.solicitar(PEDIDO, ADMIN)).isInstanceOf(ServicoIndisponivelException.class);
        assertThat(service.listar()).singleElement()
                .extracting(SolicitacaoResponse::status).isEqualTo(StatusTreinamento.FALHOU);
    }

    @Test
    @DisplayName("Listener leva a EM_ANDAMENTO e CONCLUIDO, com acuracia e versao")
    void acompanha() {
        Long id = service.solicitar(PEDIDO, ADMIN).id();

        listener.receber(new StatusRecebido(id, StatusTreinamento.EM_ANDAMENTO, null, null, null));
        assertThat(service.buscar(id).status()).isEqualTo(StatusTreinamento.EM_ANDAMENTO);

        listener.receber(new StatusRecebido(id, StatusTreinamento.CONCLUIDO, 0.91, 4, null));
        SolicitacaoResponse fim = service.buscar(id);
        assertThat(fim.status()).isEqualTo(StatusTreinamento.CONCLUIDO);
        assertThat(fim.acuracia()).isEqualTo(0.91);
        assertThat(fim.versaoModelo()).isEqualTo(4);
        assertThat(fim.atualizadoEm()).isAfterOrEqualTo(fim.criadoEm());
    }

    @Test
    @DisplayName("Mensagem repetida ou atrasada nao volta um treino terminado")
    void naoRegride() {
        Long id = service.solicitar(PEDIDO, ADMIN).id();
        listener.receber(new StatusRecebido(id, StatusTreinamento.CONCLUIDO, 0.91, 4, null));

        listener.receber(new StatusRecebido(id, StatusTreinamento.EM_ANDAMENTO, null, null, null));
        listener.receber(new StatusRecebido(id, StatusTreinamento.FALHOU, null, null, "x"));

        assertThat(service.buscar(id).status()).isEqualTo(StatusTreinamento.CONCLUIDO);
        assertThat(service.buscar(id).versaoModelo()).isEqualTo(4);
    }

    @Test
    @DisplayName("Falha do ML guarda a mensagem")
    void falhou() {
        Long id = service.solicitar(PEDIDO, ADMIN).id();
        listener.receber(new StatusRecebido(id, StatusTreinamento.FALHOU, null, null, "Erro interno"));
        assertThat(service.buscar(id).mensagem()).isEqualTo("Erro interno");
    }

    @Test
    @DisplayName("Status de id desconhecido ou fora do contrato e ignorado; buscar inexistente da 404")
    void desconhecido() {
        listener.receber(new StatusRecebido(999L, StatusTreinamento.CONCLUIDO, 0.9, 2, null));
        listener.receber(new StatusRecebido(null, null, null, null, null));
        assertThatThrownBy(() -> service.buscar(999L)).isInstanceOf(NaoEncontradoException.class);
    }
}
