package br.com.nevvesdev.coursesubs;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.UUID;

import javax.sql.DataSource;

import br.com.nevvesdev.coursesubs.domain.billing.CheckoutSession;
import br.com.nevvesdev.coursesubs.domain.billing.PaymentGateway;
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
class SubscriptionIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private DataSource dataSource;

    @MockitoBean
    private PaymentGateway paymentGateway;

    private String email;
    private String token;

    @BeforeEach
    void cadastrarELogar() throws Exception {
        email = "assinante-" + UUID.randomUUID() + "@exemplo.com";
        mockMvc.perform(post("/api/v1/auth/register").contentType(MediaType.APPLICATION_JSON)
                        .content("""
                        {"name": "Assinante", "email": "%s", "password": "senha-segura-123"}
                        """.formatted(email)))
                .andExpect(status().isCreated());
        String resposta = mockMvc.perform(post("/api/v1/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content("""
                        {"email": "%s", "password": "senha-segura-123"}
                        """.formatted(email)))
                .andReturn().getResponse().getContentAsString();
        token = JsonPath.read(resposta, "$.accessToken");
    }

    @Test
    void deveCriarAssinaturaPendente() throws Exception {
        var sessao = sessao(CheckoutSession.Status.OPEN);
        when(paymentGateway.criarCheckout(any())).thenReturn(sessao);

        checkout("MONTHLY").andExpect(status().isOk())
                .andExpect(jsonPath("$.checkoutUrl").value(sessao.url()));

        assinatura().andExpect(jsonPath("$.status").value("INCOMPLETE"))
                .andExpect(jsonPath("$.planCode").value("MONTHLY"));
    }

    @Test
    void deveReaproveitarCheckoutAbertoNoCliqueDuplo() throws Exception {
        var sessao = sessao(CheckoutSession.Status.OPEN);
        when(paymentGateway.criarCheckout(any())).thenReturn(sessao);
        when(paymentGateway.buscarCheckout(sessao.id())).thenReturn(sessao);

        checkout("MONTHLY").andExpect(status().isOk());
        checkout("MONTHLY").andExpect(jsonPath("$.checkoutUrl").value(sessao.url()));

        verify(paymentGateway, times(1)).criarCheckout(any());
    }

    @Test
    void deveExpirarCheckoutAnteriorAoTrocarDePlano() throws Exception {
        var mensal = sessao(CheckoutSession.Status.OPEN);
        var anual = sessao(CheckoutSession.Status.OPEN);
        when(paymentGateway.criarCheckout(any())).thenReturn(mensal, anual);
        when(paymentGateway.buscarCheckout(mensal.id())).thenReturn(mensal);

        checkout("MONTHLY").andExpect(status().isOk());
        checkout("ANNUAL").andExpect(jsonPath("$.checkoutUrl").value(anual.url()));

        verify(paymentGateway).expirarCheckout(mensal.id());
        assinatura().andExpect(jsonPath("$.planCode").value("ANNUAL"));
    }

    @Test
    void deveRecusarNovoCheckoutComPagamentoEmConfirmacao() throws Exception {
        var sessao = sessao(CheckoutSession.Status.OPEN);
        when(paymentGateway.criarCheckout(any())).thenReturn(sessao);
        when(paymentGateway.buscarCheckout(sessao.id()))
                .thenReturn(new CheckoutSession(sessao.id(), null, CheckoutSession.Status.COMPLETE));

        checkout("MONTHLY").andExpect(status().isOk());
        checkout("MONTHLY").andExpect(status().isConflict());
    }

    @Test
    void deveRecusarCheckoutDeQuemJaTemAssinaturaAtiva() throws Exception {
        when(paymentGateway.criarCheckout(any())).thenReturn(sessao(CheckoutSession.Status.OPEN));
        checkout("MONTHLY").andExpect(status().isOk());
        new JdbcTemplate(dataSource).update(
                "UPDATE subscriptions SET status = 'ACTIVE' WHERE user_id = "
                        + "(SELECT id FROM users WHERE email = ?)", email);

        checkout("MONTHLY").andExpect(status().isConflict());
    }

    @Test
    void naoDeveAtivarAssinaturaPelaPaginaDeSucesso() throws Exception {
        when(paymentGateway.criarCheckout(any())).thenReturn(sessao(CheckoutSession.Status.OPEN));
        checkout("MONTHLY").andExpect(status().isOk());

        mockMvc.perform(get("/api/v1/checkout/success")).andExpect(status().isOk());

        assinatura().andExpect(jsonPath("$.status").value("INCOMPLETE"));
    }

    @Test
    void devePermitirTentarDeNovoQuandoOStripeFalha() throws Exception {
        when(paymentGateway.criarCheckout(any()))
                .thenThrow(new PaymentGatewayException(new RuntimeException("fora do ar")))
                .thenReturn(sessao(CheckoutSession.Status.OPEN));

        checkout("MONTHLY").andExpect(status().isBadGateway());
        checkout("MONTHLY").andExpect(status().isOk());
    }

    @Test
    void deveValidarPlanoEExigirLogin() throws Exception {
        checkout("INEXISTENTE").andExpect(status().isNotFound());
        checkout("").andExpect(status().isBadRequest());
        mockMvc.perform(get("/api/v1/subscriptions/me")).andExpect(status().isUnauthorized());
    }

    private ResultActions checkout(String planCode) throws Exception {
        return mockMvc.perform(post("/api/v1/subscriptions/checkout")
                .header("Authorization", "Bearer " + token)
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"planCode": "%s"}
                        """.formatted(planCode)));
    }

    private ResultActions assinatura() throws Exception {
        return mockMvc.perform(get("/api/v1/subscriptions/me")
                .header("Authorization", "Bearer " + token));
    }

    private static CheckoutSession sessao(CheckoutSession.Status status) {
        String id = "cs_test_" + UUID.randomUUID();
        return new CheckoutSession(id, "https://checkout.stripe.test/" + id, status);
    }
}