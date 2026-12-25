package br.com.nevvesdev.coursesubs.domain.billing;

import java.util.UUID;

public record CheckoutRequest(UUID subscriptionId, String planCode, String customerEmail,
                              String idempotencyKey) {
}