package br.com.nevvesdev.coursesubs.controller.billing;

import br.com.nevvesdev.coursesubs.service.billing.WebhookService;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class StripeWebhookController {

    private final WebhookService webhookService;

    public StripeWebhookController(WebhookService webhookService) {
        this.webhookService = webhookService;
    }

    // O corpo precisa chegar como texto bruto: a assinatura é calculada sobre ele.
    @PostMapping("/api/v1/webhooks/stripe")
    public void receber(@RequestBody String payload,
                        @RequestHeader(value = "Stripe-Signature", required = false) String assinatura) {
        webhookService.processar(payload, assinatura);
    }
}