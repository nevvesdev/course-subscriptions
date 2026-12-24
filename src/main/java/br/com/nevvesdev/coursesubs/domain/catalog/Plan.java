package br.com.nevvesdev.coursesubs.domain.catalog;

import java.util.UUID;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

/** Plano de assinatura. Somente leitura para a aplicação: é mantido por migrations. */
@Entity
@Table(name = "plans")
public class Plan {

    @Id
    private UUID id;

    private String code;

    private String name;

    @Column(name = "price_cents")
    private long priceCents;

    private String currency;

    @Enumerated(EnumType.STRING)
    @Column(name = "billing_interval")
    private BillingInterval billingInterval;

    private boolean active;

    protected Plan() {
    }

    public UUID getId() {
        return id;
    }

    public String getCode() {
        return code;
    }

    public String getName() {
        return name;
    }

    public long getPriceCents() {
        return priceCents;
    }

    public String getCurrency() {
        return currency;
    }

    public BillingInterval getBillingInterval() {
        return billingInterval;
    }
}