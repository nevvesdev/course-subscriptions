CREATE TABLE plans (
    id               UUID         PRIMARY KEY,
    code             VARCHAR(30)  NOT NULL,
    name             VARCHAR(80)  NOT NULL,
    price_cents      BIGINT       NOT NULL,
    currency         VARCHAR(3)   NOT NULL,
    billing_interval VARCHAR(10)  NOT NULL,
    active           BOOLEAN      NOT NULL DEFAULT TRUE,
    CONSTRAINT uk_plans_code UNIQUE (code),
    CONSTRAINT ck_plans_price CHECK (price_cents > 0),
    CONSTRAINT ck_plans_interval CHECK (billing_interval IN ('MONTH', 'YEAR'))
);

-- modo de teste
INSERT INTO plans (id, code, name, price_cents, currency, billing_interval)
VALUES (gen_random_uuid(), 'MONTHLY', 'Plano Mensal', 2990, 'BRL', 'MONTH'),
       (gen_random_uuid(), 'ANNUAL', 'Plano Anual', 29900, 'BRL', 'YEAR');