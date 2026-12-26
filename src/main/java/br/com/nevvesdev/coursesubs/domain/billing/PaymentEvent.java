package br.com.nevvesdev.coursesubs.domain.billing;

import java.util.UUID;

public record PaymentEvent(String id, String type, String providerSubscriptionId,
                           UUID localSubscriptionId) {
}