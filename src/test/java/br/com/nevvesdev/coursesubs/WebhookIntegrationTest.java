package br.com.nevvesdev.coursesubs;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.HexFormat;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import javax.sql.DataSource;

import br.com.nevvesdev.coursesubs.domain.billing.CheckoutSession;
import br.com.nevvesdev.coursesubs.domain.billing.PaymentGateway;
import br.com.nevvesdev.coursesubs.domain.billing.ProviderSubscription;
import br.com.nevvesdev.coursesubs.domain.billing.SubscriptionStatus;
import br.com.nevvesdev.coursesubs.exception.PaymentGatewayException;
import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

@Import(TestcontainersConfiguration.class)
@SpringBootTest
@AutoConfigureMockMvc
class WebhookIntegrationTest {

    private static final String SEGREDO = "whsec_segredo_falso_dos_testes";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private DataSource dataSource;

    @MockitoBean
    private PaymentGateway paymentGateway;

    private JdbcTemplate jdbc;
    private String token;
    private UUID idLocal;
    private String idRemoto;

    @BeforeEach
    void criarAssinaturaPendente() throws Exception {
        jdbc = new JdbcTemplate(dataSource);
        idRemoto = "sub_" + UUID.randomUUID();
        String email = "webhook-" + UUID.randomUUID() + "@exemplo.com";
        String credenciais = """
                {"name": "Assinante", "email": "%s", "password": "senha-segura-123"}
                """.formatted(email);

        mockMvc.perform(post("/api/v1/auth/register")
                .contentType(MediaType.APPLICATION_JSON).content(credenciais));
        String resposta = mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON).content(credenciais))
                .andReturn().getResponse().getContentAsString();
        token = JsonPath.read(resposta, "$.accessToken");

        when(paymentGateway.criarCheckout(any())).thenReturn(new CheckoutSession(
                "cs_" + UUID.randomUUID(), "https://checkout.stripe.test", CheckoutSession.Status.OPEN));
        mockMvc.perform(post("/api/v1/subscriptions/checkout")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"planCode\": \"MONTHLY\"}"))
                .andExpect(status().isOk());

        idLocal = jdbc.queryForObject(
                "SELECT s.id FROM subscriptions s JOIN users u ON u.id = s.user_id WHERE u.email = ?",
                UUID.class, email);
    }

    @Test
    void pagamentoAprovadoDeveLiberarOAcesso() throws Exception {
        conteudo().andExpect(status().isForbidden());
        stripeInforma(SubscriptionStatus.ACTIVE);

        enviar(checkoutConcluido(novoEvento())).andExpect(status().isOk());

        assertThat(statusLocal()).isEqualTo("ACTIVE");
        conteudo().andExpect(status().isOk());
    }

    @Test
    void webhookDuplicadoDeveSerProcessadoUmaUnicaVez() throws Exception {
        stripeInforma(SubscriptionStatus.ACTIVE);
        String idEvento = novoEvento();
        String payload = fatura(idEvento, "invoice.paid");

        for (int envio = 0; envio < 3; envio++) {
            enviar(payload).andExpect(status().isOk());
        }

        assertThat(registros(idEvento)).isEqualTo(1);
        verify(paymentGateway, times(1)).buscarAssinatura(idRemoto);
    }

    @Test
    void duplicatasSimultaneasDevemAlterarAAssinaturaUmaUnicaVez() throws Exception {
        var barreira = new CyclicBarrier(2);
        ProviderSubscription ativa = estado(SubscriptionStatus.ACTIVE);
        when(paymentGateway.buscarAssinatura(idRemoto)).thenAnswer(chamada -> {
            barreira.await(10, TimeUnit.SECONDS); // garante que as duas passaram da pré-checagem
            return ativa;
        });
        String idEvento = novoEvento();
        String payload = fatura(idEvento, "invoice.paid");
        long versaoAntes = versao();
        Callable<Integer> envio = () -> enviar(payload).andReturn().getResponse().getStatus();

        try (var executor = Executors.newFixedThreadPool(2)) {
            for (var resultado : executor.invokeAll(List.of(envio, envio), 30, TimeUnit.SECONDS)) {
                assertThat(resultado.get()).isEqualTo(200);
            }
        }

        assertThat(registros(idEvento)).isEqualTo(1);
        assertThat(versao()).isEqualTo(versaoAntes + 1);
    }

    @Test
    void assinaturaInvalidaDeveSerRecusada() throws Exception {
        String payload = fatura(novoEvento(), "invoice.paid");

        enviar(payload, "whsec_outro_segredo").andExpect(status().isBadRequest());
        mockMvc.perform(post("/api/v1/webhooks/stripe")
                        .contentType(MediaType.APPLICATION_JSON).content(payload))
                .andExpect(status().isBadRequest());

        assertThat(statusLocal()).isEqualTo("INCOMPLETE");
        verifyNoInteractions(paymentGatewaySemCheckout());
    }

    @Test
    void pagamentoRecusadoDeveBloquearOAcesso() throws Exception {
        stripeInforma(SubscriptionStatus.ACTIVE);
        enviar(fatura(novoEvento(), "invoice.paid"));
        stripeInforma(SubscriptionStatus.PAST_DUE);

        enviar(fatura(novoEvento(), "invoice.payment_failed")).andExpect(status().isOk());

        assertThat(statusLocal()).isEqualTo("PAST_DUE");
        conteudo().andExpect(status().isForbidden());
    }

    @Test
    void assinaturaCanceladaNaoDeveVoltarASerAtivada() throws Exception {
        stripeInforma(SubscriptionStatus.CANCELED);
        enviar(assinaturaRemovida(novoEvento())).andExpect(status().isOk());
        stripeInforma(SubscriptionStatus.ACTIVE);

        enviar(fatura(novoEvento(), "invoice.paid")).andExpect(status().isOk());

        assertThat(statusLocal()).isEqualTo("CANCELED");
        conteudo().andExpect(status().isForbidden());
    }

    @Test
    void eventoAtrasadoNaoDeveSobrescreverOEstadoAtual() throws Exception {
        stripeInforma(SubscriptionStatus.ACTIVE);
        enviar(fatura(novoEvento(), "invoice.paid"));

        // A falha antiga chega depois do pagamento; o Stripe continua informando "ativa".
        enviar(fatura(novoEvento(), "invoice.payment_failed")).andExpect(status().isOk());

        assertThat(statusLocal()).isEqualTo("ACTIVE");
    }

    @Test
    void falhaAoConsultarOStripeNaoDeveMarcarOEventoComoProcessado() throws Exception {
        when(paymentGateway.buscarAssinatura(idRemoto))
                .thenThrow(new PaymentGatewayException(new RuntimeException("fora do ar")))
                .thenReturn(estado(SubscriptionStatus.ACTIVE));
        String idEvento = novoEvento();
        String payload = fatura(idEvento, "invoice.paid");

        enviar(payload).andExpect(status().isBadGateway());
        assertThat(registros(idEvento)).isZero();

        enviar(payload).andExpect(status().isOk());
        assertThat(statusLocal()).isEqualTo("ACTIVE");
    }

    @Test
    void eventoSemInteresseDeveSerApenasConfirmado() throws Exception {
        enviar(evento(novoEvento(), "customer.created", "{\"object\": \"customer\"}"))
                .andExpect(status().isOk());

        assertThat(statusLocal()).isEqualTo("INCOMPLETE");
    }

    @Test
    void eventosDiferentesSimultaneosDevemSerAmbosRegistrados() throws Exception {
        var barreira = new CyclicBarrier(2);
        var consultas = new AtomicInteger();
        ProviderSubscription ativa = estado(SubscriptionStatus.ACTIVE);
        when(paymentGateway.buscarAssinatura(idRemoto)).thenAnswer(chamada -> {
            if (consultas.incrementAndGet() <= 2) {
                barreira.await(10, TimeUnit.SECONDS); // os dois leem a mesma versão
            }
            return ativa;
        });
        String primeiro = novoEvento();
        String segundo = novoEvento();
        long versaoAntes = versao();
        Callable<Integer> pago = () -> enviar(fatura(primeiro, "invoice.paid"))
                .andReturn().getResponse().getStatus();
        Callable<Integer> concluido = () -> enviar(checkoutConcluido(segundo))
                .andReturn().getResponse().getStatus();

        try (var executor = Executors.newFixedThreadPool(2)) {
            for (var resultado : executor.invokeAll(List.of(pago, concluido), 30, TimeUnit.SECONDS)) {
                assertThat(resultado.get()).isEqualTo(200);
            }
        }

        assertThat(registros(primeiro)).isEqualTo(1);
        assertThat(registros(segundo)).isEqualTo(1);
        assertThat(versao()).isEqualTo(versaoAntes + 1);
        assertThat(consultas.get()).isEqualTo(3); // a perdedora releu e consultou de novo
    }

    private PaymentGateway paymentGatewaySemCheckout() {
        org.mockito.Mockito.clearInvocations(paymentGateway);
        return paymentGateway;
    }

    private void stripeInforma(SubscriptionStatus status) {
        when(paymentGateway.buscarAssinatura(idRemoto)).thenReturn(estado(status));
    }

    private ProviderSubscription estado(SubscriptionStatus status) {
        return new ProviderSubscription(idRemoto, "cus_teste", status,
                Instant.parse("2027-01-26T00:00:00Z"), idLocal);
    }

    private String checkoutConcluido(String idEvento) {
        return evento(idEvento, "checkout.session.completed", """
                {"object": "checkout.session", "subscription": "%s", "client_reference_id": "%s"}
                """.formatted(idRemoto, idLocal));
    }

    private String fatura(String idEvento, String tipo) {
        return evento(idEvento, tipo, """
                {"object": "invoice", "parent": {"subscription_details":
                  {"subscription": "%s", "metadata": {"subscription_id": "%s"}}}}
                """.formatted(idRemoto, idLocal));
    }

    private String assinaturaRemovida(String idEvento) {
        return evento(idEvento, "customer.subscription.deleted", """
                {"id": "%s", "object": "subscription", "metadata": {"subscription_id": "%s"}}
                """.formatted(idRemoto, idLocal));
    }

    private static String evento(String id, String tipo, String objeto) {
        return """
                {"id": "%s", "object": "event", "type": "%s", "data": {"object": %s}}
                """.formatted(id, tipo, objeto);
    }

    private ResultActions enviar(String payload) throws Exception {
        return enviar(payload, SEGREDO);
    }

    private ResultActions enviar(String payload, String segredo) throws Exception {
        long momento = Instant.now().getEpochSecond();
        Mac mac = Mac.getInstance("HmacSHA256");
        mac.init(new SecretKeySpec(segredo.getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
        String hash = HexFormat.of().formatHex(
                mac.doFinal((momento + "." + payload).getBytes(StandardCharsets.UTF_8)));
        return mockMvc.perform(post("/api/v1/webhooks/stripe")
                .header("Stripe-Signature", "t=" + momento + ",v1=" + hash)
                .contentType(MediaType.APPLICATION_JSON)
                .content(payload));
    }

    private ResultActions conteudo() throws Exception {
        return mockMvc.perform(get("/api/v1/content/lessons").header("Authorization", "Bearer " + token));
    }

    private String statusLocal() {
        return jdbc.queryForObject("SELECT status FROM subscriptions WHERE id = ?", String.class, idLocal);
    }

    private long versao() {
        return jdbc.queryForObject("SELECT version FROM subscriptions WHERE id = ?", Long.class, idLocal);
    }

    private int registros(String idEvento) {
        return jdbc.queryForObject("SELECT count(*) FROM processed_events WHERE event_id = ?",
                Integer.class, idEvento);
    }

    private static String novoEvento() {
        return "evt_" + UUID.randomUUID();
    }
}