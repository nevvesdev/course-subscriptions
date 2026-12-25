package br.com.nevvesdev.coursesubs;

import static org.assertj.core.api.Assertions.assertThat;

import java.net.InetSocketAddress;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicReference;

import br.com.nevvesdev.coursesubs.config.StripeProperties;
import br.com.nevvesdev.coursesubs.domain.billing.CheckoutRequest;
import br.com.nevvesdev.coursesubs.domain.billing.CheckoutSession;
import br.com.nevvesdev.coursesubs.infrastructure.stripe.StripePaymentGateway;
import com.stripe.StripeClient;
import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.Test;

class StripePaymentGatewayTest {

    @Test
    void deveEnviarPrecoReferenciaEChaveDeIdempotenciaAoStripe() throws Exception {
        var corpoRecebido = new AtomicReference<String>();
        var chaveRecebida = new AtomicReference<String>();
        HttpServer servidor = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        servidor.createContext("/v1/checkout/sessions", troca -> {
            corpoRecebido.set(URLDecoder.decode(
                    new String(troca.getRequestBody().readAllBytes(), StandardCharsets.UTF_8),
                    StandardCharsets.UTF_8));
            chaveRecebida.set(troca.getRequestHeaders().getFirst("Idempotency-Key"));
            byte[] resposta = """
                    {"id":"cs_test_1","object":"checkout.session","status":"open",
                     "url":"https://checkout.stripe.test/cs_test_1"}
                    """.getBytes(StandardCharsets.UTF_8);
            troca.getResponseHeaders().add("Content-Type", "application/json");
            troca.sendResponseHeaders(200, resposta.length);
            troca.getResponseBody().write(resposta);
            troca.close();
        });
        servidor.start();

        try {
            StripeClient cliente = StripeClient.builder()
                    .setApiKey("sk_test_falsa")
                    .setApiBase("http://127.0.0.1:" + servidor.getAddress().getPort())
                    .build();
            var propriedades = new StripeProperties("sk_test_falsa",
                    Map.of("MONTHLY", "price_test_monthly"), "http://sucesso", "http://cancelado");
            UUID subscriptionId = UUID.randomUUID();

            CheckoutSession sessao = new StripePaymentGateway(cliente, propriedades).criarCheckout(
                    new CheckoutRequest(subscriptionId, "MONTHLY", "a@exemplo.com", "chave-123"));

            assertThat(sessao.status()).isEqualTo(CheckoutSession.Status.OPEN);
            assertThat(sessao.url()).endsWith("cs_test_1");
            assertThat(chaveRecebida.get()).isEqualTo("chave-123");
            assertThat(corpoRecebido.get())
                    .contains("mode=subscription")
                    .contains("price_test_monthly")
                    .contains("client_reference_id=" + subscriptionId);
        } finally {
            servidor.stop(0);
        }
    }
}