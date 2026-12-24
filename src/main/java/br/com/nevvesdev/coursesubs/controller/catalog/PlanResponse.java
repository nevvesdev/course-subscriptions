package br.com.nevvesdev.coursesubs.controller.catalog;

import br.com.nevvesdev.coursesubs.domain.catalog.BillingInterval;
import br.com.nevvesdev.coursesubs.domain.catalog.Plan;

public record PlanResponse(String code, String name, long priceCents, String currency,
                           BillingInterval billingInterval) {

    static PlanResponse de(Plan plan) {
        return new PlanResponse(plan.getCode(), plan.getName(), plan.getPriceCents(),
                plan.getCurrency(), plan.getBillingInterval());
    }
}