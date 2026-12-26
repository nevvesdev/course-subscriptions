package br.com.nevvesdev.coursesubs.infrastructure.stripe;

import java.util.UUID;

import br.com.nevvesdev.coursesubs.domain.billing.PaymentEvent;
import br.com.nevvesdev.coursesubs.domain.billing.WebhookVerifier;
import br.com.nevvesdev.coursesubs.exception.InvalidWebhookSignatureException;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import com.google.gson.JsonParser;
import com.stripe.exception.SignatureVerificationException;
import com.stripe.model.Event;
import com.stripe.net.Webhook;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

@Component
public class StripeWebhookVerifier implements WebhookVerifier {

    private final String segredo;

    public StripeWebhookVerifier(@Value("${app.stripe.webhook-secret}") String segredo) {
        if (!segredo.startsWith("whsec_")) {
            throw new IllegalStateException("Defina STRIPE_WEBHOOK_SECRET (whsec_...)");
        }
        this.segredo = segredo;
    }

    @Override
    public PaymentEvent verificar(String payload, String assinatura) {
        if (assinatura == null) {
            throw new InvalidWebhookSignatureException();
        }
        Event event;
        try {
            event = Webhook.constructEvent(payload, assinatura, segredo);
        } catch (SignatureVerificationException | JsonParseException ex) {
            throw new InvalidWebhookSignatureException();
        }
        return converter(event);
    }

    // Lemos só os identificadores. O estado vem da consulta ao Stripe.
    private static PaymentEvent converter(Event event) {
        JsonObject objeto = JsonParser.parseString(event.getDataObjectDeserializer().getRawJson())
                .getAsJsonObject();
        return switch (event.getType()) {
            case "checkout.session.completed" -> evento(event,
                    texto(objeto, "subscription"),
                    texto(objeto, "client_reference_id"));
            case "customer.subscription.created", "customer.subscription.updated",
                 "customer.subscription.deleted" -> evento(event,
                    texto(objeto, "id"),
                    texto(objeto, "metadata", "subscription_id"));
            case "invoice.paid", "invoice.payment_failed" -> evento(event,
                    texto(objeto, "parent", "subscription_details", "subscription"),
                    texto(objeto, "parent", "subscription_details", "metadata", "subscription_id"));
            default -> evento(event, null, null);
        };
    }

    private static PaymentEvent evento(Event event, String idRemoto, String idLocal) {
        return new PaymentEvent(event.getId(), event.getType(), idRemoto,
                idLocal == null ? null : UUID.fromString(idLocal));
    }

    private static String texto(JsonObject objeto, String... caminho) {
        JsonElement atual = objeto;
        for (String chave : caminho) {
            if (atual == null || !atual.isJsonObject()) {
                return null;
            }
            atual = atual.getAsJsonObject().get(chave);
        }
        return atual != null && atual.isJsonPrimitive() ? atual.getAsString() : null;
    }
}