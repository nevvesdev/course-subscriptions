package br.com.nevvesdev.coursesubs.domain.billing;

public interface WebhookVerifier {

    PaymentEvent verificar(String payload, String assinatura);
}