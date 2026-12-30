package br.com.nevvesdev.coursesubs;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;

import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

import br.com.nevvesdev.coursesubs.domain.billing.PaymentGateway;
import br.com.nevvesdev.coursesubs.domain.billing.ProviderSubscription;
import br.com.nevvesdev.coursesubs.domain.billing.Subscription;
import br.com.nevvesdev.coursesubs.domain.billing.SubscriptionRepository;
import br.com.nevvesdev.coursesubs.domain.billing.SubscriptionStatus;
import br.com.nevvesdev.coursesubs.domain.catalog.PlanRepository;
import br.com.nevvesdev.coursesubs.domain.identity.User;
import br.com.nevvesdev.coursesubs.domain.identity.UserRepository;
import br.com.nevvesdev.coursesubs.exception.PaymentGatewayException;
import br.com.nevvesdev.coursesubs.service.billing.ReconciliationService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

@Import(TestcontainersConfiguration.class)
@SpringBootTest
@AutoConfigureMockMvc
class ReconciliationIntegrationTest {

    @Autowired
    private ReconciliationService reconciliationService;

    @Autowired
    private SubscriptionRepository subscriptions;

    @Autowired
    private UserRepository users;

    @Autowired
    private PlanRepository plans;

    @MockitoBean
    private PaymentGateway paymentGateway;

    @Test
    void deveAtivarQuandoOWebhookDoPagamentoSePerde() {
        Subscription pendente = criarPendente();
        stripeInforma(pendente, SubscriptionStatus.ACTIVE);

        reconciliationService.reconciliar();

        assertThat(statusDe(pendente)).isEqualTo(SubscriptionStatus.ACTIVE);
    }

    @Test
    void deveCancelarQuandoOWebhookDoCancelamentoSePerde() {
        Subscription assinatura = criarPendente();
        stripeInforma(assinatura, SubscriptionStatus.ACTIVE);
        reconciliationService.reconciliar();
        stripeInforma(assinatura, SubscriptionStatus.CANCELED);

        reconciliationService.reconciliar();

        assertThat(statusDe(assinatura)).isEqualTo(SubscriptionStatus.CANCELED);
    }

    @Test
    void checkoutSemPagamentoDeveContinuarPendente() {
        Subscription pendente = criarPendente();
        when(paymentGateway.buscarAssinaturaDoCheckout(pendente.getCheckoutSessionId()))
                .thenReturn(Optional.empty());

        reconciliationService.reconciliar();

        assertThat(statusDe(pendente)).isEqualTo(SubscriptionStatus.INCOMPLETE);
    }

    @Test
    void falhaEmUmaAssinaturaNaoDeveImpedirAsDemais() {
        Subscription comFalha = criarPendente();
        Subscription saudavel = criarPendente();
        when(paymentGateway.buscarAssinaturaDoCheckout(comFalha.getCheckoutSessionId()))
                .thenThrow(new PaymentGatewayException(new RuntimeException("fora do ar")));
        stripeInforma(saudavel, SubscriptionStatus.ACTIVE);

        reconciliationService.reconciliar();

        assertThat(statusDe(comFalha)).isEqualTo(SubscriptionStatus.INCOMPLETE);
        assertThat(statusDe(saudavel)).isEqualTo(SubscriptionStatus.ACTIVE);
    }

    private Subscription criarPendente() {
        User user = users.saveAndFlush(new User("Teste",
                "reconciliacao-" + UUID.randomUUID() + "@exemplo.com", "hash-sem-uso"));
        UUID planId = plans.findByCodeAndActiveTrue("MONTHLY").orElseThrow().getId();
        Subscription subscription = Subscription.iniciar(user.getId(), planId);
        subscription.registrarCheckout(planId, "cs_" + UUID.randomUUID());
        return subscriptions.saveAndFlush(subscription);
    }

    private void stripeInforma(Subscription subscription, SubscriptionStatus status) {
        String idRemoto = "sub_" + subscription.getId();
        when(paymentGateway.buscarAssinaturaDoCheckout(subscription.getCheckoutSessionId()))
                .thenReturn(Optional.of(idRemoto));
        when(paymentGateway.buscarAssinatura(idRemoto)).thenReturn(new ProviderSubscription(
                idRemoto, "cus_teste", status, Instant.parse("2027-01-29T00:00:00Z"),
                subscription.getId()));
    }

    private SubscriptionStatus statusDe(Subscription subscription) {
        return subscriptions.findById(subscription.getId()).orElseThrow().getStatus();
    }
}