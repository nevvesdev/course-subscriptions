CREATE TABLE subscriptions (
    id                         UUID         PRIMARY KEY,
    user_id                    UUID         NOT NULL REFERENCES users (id),
    plan_id                    UUID         NOT NULL REFERENCES plans (id),
    status                     VARCHAR(20)  NOT NULL,
    stripe_checkout_session_id VARCHAR(255),
    version                    BIGINT       NOT NULL,
    created_at                 TIMESTAMPTZ  NOT NULL,
    updated_at                 TIMESTAMPTZ  NOT NULL,
    CONSTRAINT uk_subscriptions_session UNIQUE (stripe_checkout_session_id),
    CONSTRAINT ck_subscriptions_status
        CHECK (status IN ('INCOMPLETE', 'ACTIVE', 'PAST_DUE', 'CANCELED'))
);

-- No máximo uma assinatura não cancelada por usuário, mesmo com requisições simultâneas.
CREATE UNIQUE INDEX uk_subscriptions_usuario_aberta
    ON subscriptions (user_id) WHERE status <> 'CANCELED';