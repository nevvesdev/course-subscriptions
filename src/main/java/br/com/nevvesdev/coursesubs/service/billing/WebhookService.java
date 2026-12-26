package br.com.nevvesdev.coursesubs.service.billing;

import br.com.nevvesdev.coursesubs.domain.billing.PaymentEvent;
import br.com.nevvesdev.coursesubs.domain.billing.PaymentGateway;
import br.com.nevvesdev.coursesubs.domain.billing.ProcessedEventRepository;
import br.com.nevvesdev.coursesubs.domain.billing.ProviderSubscription;
import br.com.nevvesdev.coursesubs.domain.billing.Subscription;
import br.com.nevvesdev.coursesubs.domain.billing.SubscriptionRepository;
import br.com.nevvesdev.coursesubs.domain.billing.WebhookVerifier;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

@Service
public class WebhookService {

    private static final Logger log = LoggerFactory.getLogger(WebhookService.class);
    private static final int MAXIMO_DE_TENTATIVAS = 5;

    private final WebhookVerifier verifier;
    private final PaymentGateway paymentGateway;
    private final SubscriptionRepository subscriptions;
    private final ProcessedEventRepository processedEvents;
    private final TransactionTemplate transacao;

    public WebhookService(WebhookVerifier verifier, PaymentGateway paymentGateway,
                          SubscriptionRepository subscriptions, ProcessedEventRepository processedEvents,
                          PlatformTransactionManager transactionManager) {
        this.verifier = verifier;
        this.paymentGateway = paymentGateway;
        this.subscriptions = subscriptions;
        this.processedEvents = processedEvents;
        this.transacao = new TransactionTemplate(transactionManager);
    }

    public void processar(String payload, String assinatura) {
        PaymentEvent evento = verifier.verificar(payload, assinatura);
        if (evento.providerSubscriptionId() == null || evento.localSubscriptionId() == null) {
            log.info("Evento {} ignorado ({})", evento.id(), evento.type());
            return;
        }
        // Eventos diferentes da mesma assinatura chegam juntos: em caso de disputa, relê e repete.
        for (int tentativa = 1; ; tentativa++) {
            try {
                aplicar(evento);
                return;
            } catch (OptimisticLockingFailureException ex) {
                if (tentativa == MAXIMO_DE_TENTATIVAS) {
                    throw ex;
                }
            }
        }
    }

    private void aplicar(PaymentEvent evento) {
        if (processedEvents.existsById(evento.id())) {
            return;
        }
        Subscription subscription = subscriptions.findById(evento.localSubscriptionId()).orElse(null);
        if (subscription == null) {
            log.warn("Evento {} sem assinatura local correspondente", evento.id());
            return;
        }
        // Lemos o registro antes do Stripe: se ele mudar no meio, o bloqueio otimista acusa.
        ProviderSubscription atual = paymentGateway.buscarAssinatura(evento.providerSubscriptionId());

        transacao.executeWithoutResult(status -> {
            if (processedEvents.registrar(evento.id(), evento.type()) == 0) {
                return;
            }
            if (subscription.sincronizar(atual)) {
                subscriptions.saveAndFlush(subscription);
            } else {
                log.warn("Evento {} não altera a assinatura {}", evento.id(), subscription.getId());
            }
        });
    }
}