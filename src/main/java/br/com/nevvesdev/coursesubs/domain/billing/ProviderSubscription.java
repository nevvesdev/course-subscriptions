package br.com.nevvesdev.coursesubs.domain.billing;

import java.time.Instant;
import java.util.UUID;

/** Estado atual de uma assinatura, segundo o provedor de pagamentos. */
public record ProviderSubscription(String id, String customerId, SubscriptionStatus status,
                                   Instant currentPeriodEnd, UUID localSubscriptionId) {
}