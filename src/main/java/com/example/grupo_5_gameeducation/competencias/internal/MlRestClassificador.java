package com.example.grupo_5_gameeducation.competencias.internal;

import com.example.grupo_5_gameeducation.comum.erro.ServicoIndisponivelException;
import java.net.http.HttpClient;
import java.time.Duration;
import java.util.concurrent.Semaphore;
import java.util.concurrent.TimeUnit;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

/**
 * Adaptador de saida: implementa {@link ClassificadorPort} chamando o ml-service (FastAPI) por REST.
 * Qualquer falha vira 503: com o ML fora, o resto do Core segue normal (RNF04).
 *
 * As chamadas simultaneas sao limitadas (bulkhead). Sem limite, um pico manda centenas de pedidos de
 * uma vez, todos estouram o timeout juntos e o ML gasta CPU respondendo a quem ja desistiu (RNF01).
 */
@Component
class MlRestClassificador implements ClassificadorPort {

    static final String MENSAGEM_INDISPONIVEL = "Servico de classificacao indisponivel";

    private final RestClient restClient;
    private final Semaphore vagas;
    private final Duration timeout;

    @Autowired
    MlRestClassificador(@Value("${ml.url}") String url, @Value("${ml.timeout}") Duration timeout,
            @Value("${ml.max-simultaneas}") int maxSimultaneas) {
        this.vagas = new Semaphore(maxSimultaneas, true);
        this.timeout = timeout;
        // HTTP/1.1 fixo: por padrao o HttpClient tenta upgrade para HTTP/2, que o uvicorn nao suporta.
        HttpClient http = HttpClient.newBuilder()
                .version(HttpClient.Version.HTTP_1_1)
                .connectTimeout(timeout)
                .build();
        JdkClientHttpRequestFactory fabrica = new JdkClientHttpRequestFactory(http);
        fabrica.setReadTimeout(timeout);
        this.restClient = RestClient.builder().baseUrl(url).requestFactory(fabrica).build();
    }

    @Override
    public Classificacao classificar(DadosClassificacao dados) {
        reservarVaga();
        Classificacao resposta;
        try {
            resposta = restClient.post()
                    .uri("/classificar")
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(dados)
                    .retrieve()
                    .body(Classificacao.class);
        } catch (RestClientException e) {
            throw new ServicoIndisponivelException(MENSAGEM_INDISPONIVEL, e);
        } finally {
            vagas.release();
        }
        if (resposta == null || resposta.nivel() == null) {
            throw new ServicoIndisponivelException(MENSAGEM_INDISPONIVEL);
        }
        return resposta;
    }

    /** Espera uma vaga pelo mesmo tempo do timeout; sem vaga, falha rapido sem sobrecarregar o ML. */
    private void reservarVaga() {
        try {
            if (!vagas.tryAcquire(timeout.toMillis(), TimeUnit.MILLISECONDS)) {
                throw new ServicoIndisponivelException(MENSAGEM_INDISPONIVEL);
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new ServicoIndisponivelException(MENSAGEM_INDISPONIVEL, e);
        }
    }
}
