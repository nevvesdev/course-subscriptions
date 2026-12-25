package br.com.nevvesdev.coursesubs.domain.billing;

import java.time.Instant;
import java.util.UUID;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Version;

@Entity
@Table(name = "subscriptions")
public class Subscription {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "user_id")
    private UUID userId;

    @Column(name = "plan_id")
    private UUID planId;

    @Enumerated(EnumType.STRING)
    private SubscriptionStatus status;

    @Column(name = "stripe_checkout_session_id")
    private String checkoutSessionId;

    @Version
    private Long version;

    @Column(name = "created_at")
    private Instant createdAt;

    @Column(name = "updated_at")
    private Instant updatedAt;

    protected Subscription() {
    }

    public static Subscription iniciar(UUID userId, UUID planId) {
        Subscription subscription = new Subscription();
        subscription.userId = userId;
        subscription.planId = planId;
        subscription.status = SubscriptionStatus.INCOMPLETE;
        subscription.createdAt = Instant.now();
        subscription.updatedAt = subscription.createdAt;
        return subscription;
    }

    public void registrarCheckout(UUID planId, String checkoutSessionId) {
        if (status != SubscriptionStatus.INCOMPLETE) {
            throw new IllegalStateException("Só uma assinatura pendente pode receber um checkout.");
        }
        this.planId = planId;
        this.checkoutSessionId = checkoutSessionId;
        this.updatedAt = Instant.now();
    }

    public boolean impedeNovoCheckout() {
        return status == SubscriptionStatus.ACTIVE || status == SubscriptionStatus.PAST_DUE;
    }

    public UUID getId() {
        return id;
    }

    public UUID getPlanId() {
        return planId;
    }

    public SubscriptionStatus getStatus() {
        return status;
    }

    public String getCheckoutSessionId() {
        return checkoutSessionId;
    }
}