package br.com.nevvesdev.coursesubs.domain.billing;

/** Porta para o provedor de pagamentos. */
public interface PaymentGateway {

    CheckoutSession criarCheckout(CheckoutRequest request);

    CheckoutSession buscarCheckout(String sessionId);

    ProviderSubscription buscarAssinatura(String providerSubscriptionId);

    void expirarCheckout(String sessionId);
}