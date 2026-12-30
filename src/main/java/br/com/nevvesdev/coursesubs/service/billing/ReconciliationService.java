package br.com.nevvesdev.coursesubs.service.billing;

import java.time.Instant;
import java.util.Objects;

import br.com.nevvesdev.coursesubs.domain.billing.PaymentGateway;
import br.com.nevvesdev.coursesubs.domain.billing.ProviderSubscription;
import br.com.nevvesdev.coursesubs.domain.billing.Subscription;
import br.com.nevvesdev.coursesubs.domain.billing.SubscriptionRepository;
import br.com.nevvesdev.coursesubs.domain.billing.SubscriptionStatus;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

/** Rede de segurança para webhooks perdidos: compara o estado local com o do provedor. */
@Service
public class ReconciliationService {

    private static final Logger log = LoggerFactory.getLogger(ReconciliationService.class);

    private final SubscriptionRepository subscriptions;
    private final PaymentGateway paymentGateway;

    public ReconciliationService(SubscriptionRepository subscriptions, PaymentGateway paymentGateway) {
        this.subscriptions = subscriptions;
        this.paymentGateway = paymentGateway;
    }

    public int reconciliar() {
        int alteradas = 0;
        for (Subscription subscription : subscriptions.findByStatusNot(SubscriptionStatus.CANCELED)) {
            try {
                if (reconciliar(subscription)) {
                    alteradas++;
                }
            } catch (RuntimeException ex) {
                // Uma falha não interrompe as demais; a próxima execução tenta de novo.
                log.warn("Falha ao reconciliar a assinatura {}", subscription.getId(), ex);
            }
        }
        return alteradas;
    }

    private boolean reconciliar(Subscription subscription) {
        String idRemoto = subscription.getProviderSubscriptionId();
        if (idRemoto == null && subscription.getCheckoutSessionId() != null) {
            idRemoto = paymentGateway
                    .buscarAssinaturaDoCheckout(subscription.getCheckoutSessionId())
                    .orElse(null);
        }
        if (idRemoto == null) {
            return false;
        }
        SubscriptionStatus statusAnterior = subscription.getStatus();
        Instant fimAnterior = subscription.getCurrentPeriodEnd();

        ProviderSubscription atual = paymentGateway.buscarAssinatura(idRemoto);
        if (!subscription.sincronizar(atual)) {
            return false;
        }
        subscriptions.saveAndFlush(subscription);
        return statusAnterior != subscription.getStatus()
                || !Objects.equals(fimAnterior, subscription.getCurrentPeriodEnd());
    }
}