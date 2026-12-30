package br.com.nevvesdev.coursesubs.domain.billing;

import java.util.Optional;

/** Porta para o provedor de pagamentos. */
public interface PaymentGateway {

    CheckoutSession criarCheckout(CheckoutRequest request);

    CheckoutSession buscarCheckout(String sessionId);

    ProviderSubscription buscarAssinatura(String providerSubscriptionId);

    Optional<String> buscarAssinaturaDoCheckout(String sessionId);

    void expirarCheckout(String sessionId);
}