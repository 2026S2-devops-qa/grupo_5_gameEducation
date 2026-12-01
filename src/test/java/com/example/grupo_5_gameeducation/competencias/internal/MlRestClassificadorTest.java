package com.example.grupo_5_gameeducation.competencias.internal;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.example.grupo_5_gameeducation.catalogo.api.Nivel;
import com.example.grupo_5_gameeducation.competencias.internal.ClassificadorPort.Classificacao;
import com.example.grupo_5_gameeducation.competencias.internal.ClassificadorPort.DadosClassificacao;
import com.example.grupo_5_gameeducation.comum.erro.ServicoIndisponivelException;
import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/** Adaptador REST contra um servidor HTTP local no lugar do ml-service. */
class MlRestClassificadorTest {

    private static final DadosClassificacao DADOS = new DadosClassificacao(3, 4, 8.1, 78.0);
    private static final String OK = "{\"nivel\":\"INTERMEDIARIO\",\"confianca\":0.82,\"versaoModelo\":3}";

    private final AtomicReference<String> recebido = new AtomicReference<>();
    private HttpServer servidor;

    @BeforeEach
    void subir() throws IOException {
        servidor = HttpServer.create(new InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0);
        servidor.start();
    }

    @AfterEach
    void parar() {
        servidor.stop(0);
    }

    @Test
    @DisplayName("Manda o JSON do contrato do ml-service e le a resposta")
    void contrato() {
        responder(200, OK, 0);

        assertThat(adaptador().classificar(DADOS)).isEqualTo(new Classificacao(Nivel.INTERMEDIARIO, 0.82, 3));
        assertThat(recebido.get()).contains("\"anosExperiencia\":3", "\"cursosConcluidos\":4",
                "\"mediaNotas\":8.1", "\"notaAvaliacao\":78.0");
    }

    @Test
    @DisplayName("ML respondendo 503 vira ServicoIndisponivel")
    void mlSemModelo() {
        responder(503, "{\"erro\":\"sem modelo\"}", 0);
        indisponivel();
    }

    @Test
    @DisplayName("Resposta fora do contrato vira ServicoIndisponivel")
    void respostaInvalida() {
        responder(200, "{}", 0);
        indisponivel();
    }

    @Test
    @DisplayName("ML lento estoura o timeout e vira ServicoIndisponivel")
    void mlLento() {
        responder(200, OK, 1500);
        indisponivel();
    }

    @Test
    @DisplayName("ML desligado vira ServicoIndisponivel")
    void mlDesligado() {
        MlRestClassificador adaptador = adaptador();
        servidor.stop(0);
        assertThatThrownBy(() -> adaptador.classificar(DADOS)).isInstanceOf(ServicoIndisponivelException.class);
    }

    @Test
    @DisplayName("Nunca passa do limite de chamadas simultaneas ao ML, e quem espera a vez e atendido")
    void respeitaOLimite() throws Exception {
        ExecutorService threads = Executors.newCachedThreadPool();
        servidor.stop(0);
        servidor = HttpServer.create(new InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0);
        servidor.setExecutor(threads);
        servidor.start();
        AtomicInteger agora = new AtomicInteger();
        AtomicInteger maximo = new AtomicInteger();
        responder(200, OK, 50, () -> maximo.accumulateAndGet(agora.incrementAndGet(), Math::max), agora::decrementAndGet);
        MlRestClassificador adaptador = adaptador(2, 3000);

        List<Future<Classificacao>> chamadas = new ArrayList<>();
        for (int i = 0; i < 10; i++) {
            chamadas.add(threads.submit(() -> adaptador.classificar(DADOS)));
        }
        for (Future<Classificacao> chamada : chamadas) {
            assertThat(chamada.get(10, TimeUnit.SECONDS).nivel()).isEqualTo(Nivel.INTERMEDIARIO);
        }
        assertThat(maximo.get()).isEqualTo(2);
        threads.shutdownNow();
    }

    @Test
    @DisplayName("Sem vaga dentro do timeout, falha sem mandar o pedido ao ML")
    void semVaga() {
        AtomicInteger pedidos = new AtomicInteger();
        responder(200, OK, 0, pedidos::incrementAndGet, () -> { });

        assertThatThrownBy(() -> adaptador(0, 100).classificar(DADOS))
                .isInstanceOf(ServicoIndisponivelException.class);
        assertThat(pedidos.get()).isZero();
    }

    @Test
    @DisplayName("A vaga e devolvida depois de uma falha")
    void devolveVaga() {
        MlRestClassificador adaptador = adaptador();
        responder(503, "{}", 0);
        for (int i = 0; i < 3; i++) {
            long inicio = System.nanoTime();
            assertThatThrownBy(() -> adaptador.classificar(DADOS)).isInstanceOf(ServicoIndisponivelException.class);
            assertThat(Duration.ofNanos(System.nanoTime() - inicio)).isLessThan(Duration.ofMillis(450));
        }
    }

    private void indisponivel() {
        assertThatThrownBy(() -> adaptador().classificar(DADOS))
                .isInstanceOf(ServicoIndisponivelException.class)
                .hasMessage(MlRestClassificador.MENSAGEM_INDISPONIVEL);
    }

    private MlRestClassificador adaptador() {
        return adaptador(1, 500);
    }

    private MlRestClassificador adaptador(int maxSimultaneas, long timeoutMs) {
        return new MlRestClassificador(
                "http://" + servidor.getAddress().getAddress().getHostAddress() + ":" + servidor.getAddress().getPort(),
                Duration.ofMillis(timeoutMs), maxSimultaneas);
    }

    private void responder(int status, String corpo, long atrasoMs) {
        responder(status, corpo, atrasoMs, () -> { }, () -> { });
    }

    private void responder(int status, String corpo, long atrasoMs, Runnable aoChegar, Runnable aoSair) {
        servidor.createContext("/classificar", troca -> {
            aoChegar.run();
            recebido.set(new String(troca.getRequestBody().readAllBytes(), StandardCharsets.UTF_8));
            try {
                Thread.sleep(atrasoMs);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
            aoSair.run();
            byte[] bytes = corpo.getBytes(StandardCharsets.UTF_8);
            troca.getResponseHeaders().set("Content-Type", "application/json");
            troca.sendResponseHeaders(status, bytes.length);
            troca.getResponseBody().write(bytes);
            troca.close();
        });
    }
}
