package br.com.nevvesdev.coursesubs.infrastructure.stripe;

import java.time.Instant;
import java.util.Comparator;
import java.util.Objects;
import java.util.UUID;
import java.util.Optional;

import br.com.nevvesdev.coursesubs.domain.billing.ProviderSubscription;
import br.com.nevvesdev.coursesubs.domain.billing.SubscriptionStatus;
import com.stripe.model.SubscriptionItem;

import br.com.nevvesdev.coursesubs.config.StripeProperties;
import br.com.nevvesdev.coursesubs.domain.billing.CheckoutRequest;
import br.com.nevvesdev.coursesubs.domain.billing.CheckoutSession;
import br.com.nevvesdev.coursesubs.domain.billing.PaymentGateway;
import br.com.nevvesdev.coursesubs.exception.PaymentGatewayException;
import com.stripe.StripeClient;
import com.stripe.exception.StripeException;
import com.stripe.model.checkout.Session;
import com.stripe.net.RequestOptions;
import com.stripe.param.checkout.SessionCreateParams;
import org.springframework.stereotype.Component;

@Component
public class StripePaymentGateway implements PaymentGateway {

    private final StripeClient stripeClient;
    private final StripeProperties properties;

    public StripePaymentGateway(StripeClient stripeClient, StripeProperties properties) {
        this.stripeClient = stripeClient;
        this.properties = properties;
    }

    @Override
    public CheckoutSession criarCheckout(CheckoutRequest request) {
        String priceId = properties.prices().get(request.planCode());
        if (priceId == null) {
            throw new IllegalStateException("Plano sem preço configurado: " + request.planCode());
        }
        String subscriptionId = request.subscriptionId().toString();

        SessionCreateParams params = SessionCreateParams.builder()
                .setMode(SessionCreateParams.Mode.SUBSCRIPTION)
                .setClientReferenceId(subscriptionId)
                .setCustomerEmail(request.customerEmail())
                .setSuccessUrl(properties.successUrl())
                .setCancelUrl(properties.cancelUrl())
                .addLineItem(SessionCreateParams.LineItem.builder()
                        .setPrice(priceId)
                        .setQuantity(1L)
                        .build())
                // Permite ligar os eventos da assinatura no Stripe ao nosso registro (Fase 4).
                .setSubscriptionData(SessionCreateParams.SubscriptionData.builder()
                        .putMetadata("subscription_id", subscriptionId)
                        .build())
                .build();
        RequestOptions options = RequestOptions.builder()
                .setIdempotencyKey(request.idempotencyKey())
                .build();

        try {
            return converter(stripeClient.v1().checkout().sessions().create(params, options));
        } catch (StripeException ex) {
            throw new PaymentGatewayException(ex);
        }
    }

    @Override
    public CheckoutSession buscarCheckout(String sessionId) {
        try {
            return converter(stripeClient.v1().checkout().sessions().retrieve(sessionId));
        } catch (StripeException ex) {
            throw new PaymentGatewayException(ex);
        }
    }

    @Override
    public void expirarCheckout(String sessionId) {
        try {
            stripeClient.v1().checkout().sessions().expire(sessionId);
        } catch (StripeException ex) {
            throw new PaymentGatewayException(ex);
        }
    }

    @Override
    public ProviderSubscription buscarAssinatura(String providerSubscriptionId) {
        try {
            com.stripe.model.Subscription remota =
                    stripeClient.v1().subscriptions().retrieve(providerSubscriptionId);
            Instant fimDoPeriodo = remota.getItems().getData().stream()
                    .map(SubscriptionItem::getCurrentPeriodEnd)
                    .filter(Objects::nonNull)
                    .max(Comparator.naturalOrder())
                    .map(Instant::ofEpochSecond)
                    .orElse(null);
            String idLocal = remota.getMetadata().get("subscription_id");
            return new ProviderSubscription(remota.getId(), remota.getCustomer(),
                    converterStatus(remota.getStatus()), fimDoPeriodo,
                    idLocal == null ? null : UUID.fromString(idLocal));
        } catch (StripeException ex) {
            throw new PaymentGatewayException(ex);
        }
    }

    @Override
    public Optional<String> buscarAssinaturaDoCheckout(String sessionId) {
        try {
            return Optional.ofNullable(
                    stripeClient.v1().checkout().sessions().retrieve(sessionId).getSubscription());
        } catch (StripeException ex) {
            throw new PaymentGatewayException(ex);
        }
    }

    private static SubscriptionStatus converterStatus(String status) {
        return switch (status) {
            case "active", "trialing" -> SubscriptionStatus.ACTIVE;
            case "past_due", "unpaid", "paused" -> SubscriptionStatus.PAST_DUE;
            case "canceled", "incomplete_expired" -> SubscriptionStatus.CANCELED;
            case "incomplete" -> SubscriptionStatus.INCOMPLETE;
            default -> throw new IllegalStateException("Status de assinatura desconhecido: " + status);
        };
    }

    private static CheckoutSession converter(Session session) {
        CheckoutSession.Status status = switch (String.valueOf(session.getStatus())) {
            case "open" -> CheckoutSession.Status.OPEN;
            case "complete" -> CheckoutSession.Status.COMPLETE;
            case "expired" -> CheckoutSession.Status.EXPIRED;
            default -> throw new IllegalStateException("Status de checkout desconhecido.");
        };
        return new CheckoutSession(session.getId(), session.getUrl(), status);
    }
}