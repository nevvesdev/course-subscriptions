package br.com.nevvesdev.coursesubs.service.billing;

import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

import br.com.nevvesdev.coursesubs.domain.billing.CheckoutRequest;
import br.com.nevvesdev.coursesubs.domain.billing.CheckoutSession;
import br.com.nevvesdev.coursesubs.domain.billing.PaymentGateway;
import br.com.nevvesdev.coursesubs.domain.billing.Subscription;
import br.com.nevvesdev.coursesubs.domain.billing.SubscriptionRepository;
import br.com.nevvesdev.coursesubs.domain.billing.SubscriptionStatus;
import br.com.nevvesdev.coursesubs.domain.catalog.Plan;
import br.com.nevvesdev.coursesubs.domain.catalog.PlanRepository;
import br.com.nevvesdev.coursesubs.domain.identity.UserRepository;
import br.com.nevvesdev.coursesubs.exception.ResourceNotFoundException;
import br.com.nevvesdev.coursesubs.exception.SubscriptionConflictException;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;

/**
 * Sem {@code @Transactional} de propósito: não mantemos uma transação aberta enquanto
 * esperamos o Stripe. Cada gravação é uma transação curta do repositório.
 */
@Service
public class SubscriptionService {

    private final SubscriptionRepository subscriptionRepository;
    private final PlanRepository planRepository;
    private final UserRepository userRepository;
    private final PaymentGateway paymentGateway;

    public SubscriptionService(SubscriptionRepository subscriptionRepository, PlanRepository planRepository,
                               UserRepository userRepository, PaymentGateway paymentGateway) {
        this.subscriptionRepository = subscriptionRepository;
        this.planRepository = planRepository;
        this.userRepository = userRepository;
        this.paymentGateway = paymentGateway;
    }

    public String iniciarCheckout(UUID userId, String planCode) {
        Plan plan = planRepository.findByCodeAndActiveTrue(planCode)
                .orElseThrow(() -> new ResourceNotFoundException("Plano não encontrado."));
        String email = userRepository.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("Usuário não encontrado."))
                .getEmail();

        Subscription subscription = buscarAberta(userId)
                .orElseGet(() -> criarPendente(userId, plan.getId()));
        if (subscription.impedeNovoCheckout()) {
            throw new SubscriptionConflictException("Você já possui uma assinatura.");
        }

        String sessaoAnterior = subscription.getCheckoutSessionId();
        if (sessaoAnterior != null) {
            CheckoutSession atual = paymentGateway.buscarCheckout(sessaoAnterior);
            if (atual.status() == CheckoutSession.Status.COMPLETE) {
                throw new SubscriptionConflictException("Seu pagamento está em confirmação.");
            }
            if (atual.status() == CheckoutSession.Status.OPEN) {
                if (subscription.getPlanId().equals(plan.getId())) {
                    return atual.url();
                }
                paymentGateway.expirarCheckout(sessaoAnterior);
            }
        }

        // A mesma tentativa gera a mesma chave: se a resposta se perder, o Stripe não duplica.
        String chave = "checkout:%s:%s:%s".formatted(
                subscription.getId(), plan.getId(), Objects.toString(sessaoAnterior, "novo"));
        CheckoutSession nova = paymentGateway.criarCheckout(
                new CheckoutRequest(subscription.getId(), plan.getCode(), email, chave));

        subscription.registrarCheckout(plan.getId(), nova.id());
        subscriptionRepository.saveAndFlush(subscription);
        return nova.url();
    }

    public SubscriptionDetails consultar(UUID userId) {
        Subscription subscription = buscarAberta(userId)
                .orElseThrow(() -> new ResourceNotFoundException("Você não possui assinatura."));
        Plan plan = planRepository.findById(subscription.getPlanId())
                .orElseThrow(() -> new ResourceNotFoundException("Plano não encontrado."));
        return new SubscriptionDetails(plan.getCode(), subscription.getStatus(),
                subscription.getCurrentPeriodEnd());
    }

    private Optional<Subscription> buscarAberta(UUID userId) {
        return subscriptionRepository.findByUserIdAndStatusNot(userId, SubscriptionStatus.CANCELED);
    }

    private Subscription criarPendente(UUID userId, UUID planId) {
        try {
            return subscriptionRepository.saveAndFlush(Subscription.iniciar(userId, planId));
        } catch (DataIntegrityViolationException ex) {
            throw new SubscriptionConflictException("Já existe um checkout em andamento. Tente novamente.");
        }
    }
}