-- ═══════════════════════════════════════════════════════════
-- Smart Order Orchestrator — Schéma SQL R2DBC
-- Partie 2
-- ═══════════════════════════════════════════════════════════

CREATE TABLE IF NOT EXISTS orders (
    order_id          VARCHAR(36)    NOT NULL PRIMARY KEY,
    customer_id       VARCHAR(100)   NOT NULL,
    amount            DECIMAL(15, 2) NOT NULL,
    currency          VARCHAR(3)     NOT NULL,
    status            VARCHAR(20)    NOT NULL,
    type              VARCHAR(20)    NOT NULL,
    created_at        TIMESTAMP      NOT NULL,
    correlation_id    VARCHAR(36),

    -- PHYSICAL
    shipping_address  VARCHAR(255),
    shipping_city     VARCHAR(100),
    shipping_country  VARCHAR(100),

    -- DIGITAL
    product_key       VARCHAR(100),
    license_count     INTEGER,

    -- TOPUP
    account_id        VARCHAR(100)
);

CREATE INDEX IF NOT EXISTS idx_orders_customer_id ON orders (customer_id);
CREATE INDEX IF NOT EXISTS idx_orders_status      ON orders (status);

CREATE TABLE IF NOT EXISTS dead_letter_queue (
    order_id          VARCHAR(36)    NOT NULL PRIMARY KEY,
    correlation_id    VARCHAR(36),
    original_topic    VARCHAR(200)   NOT NULL,
    original_offset   BIGINT,
    exception_class   VARCHAR(500),
    exception_message VARCHAR(2000),
    raw_payload       TEXT,
    arrived_at        TIMESTAMP      NOT NULL,
    status            VARCHAR(20)    NOT NULL DEFAULT 'PENDING'
);

CREATE INDEX IF NOT EXISTS idx_dlq_status ON dead_letter_queue (status);
