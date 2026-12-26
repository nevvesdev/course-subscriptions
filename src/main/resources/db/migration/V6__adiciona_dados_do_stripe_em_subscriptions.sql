ALTER TABLE subscriptions
    ADD COLUMN stripe_subscription_id VARCHAR(255),
    ADD COLUMN stripe_customer_id     VARCHAR(255),
    ADD COLUMN current_period_end     TIMESTAMPTZ;

ALTER TABLE subscriptions
    ADD CONSTRAINT uk_subscriptions_stripe_id UNIQUE (stripe_subscription_id);
