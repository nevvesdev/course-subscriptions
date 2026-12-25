package br.com.nevvesdev.coursesubs.service.billing;

import br.com.nevvesdev.coursesubs.domain.billing.SubscriptionStatus;

public record SubscriptionDetails(String planCode, SubscriptionStatus status) {
}