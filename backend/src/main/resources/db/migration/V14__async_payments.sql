-- Payments become asynchronous: an order is created *awaiting payment* (stock and coupon reserved) and a
-- provider notification (webhook) later confirms or cancels it. See docs/payments.md.

ALTER TABLE orders DROP CONSTRAINT orders_status_check;
ALTER TABLE orders ADD CONSTRAINT orders_status_check
    CHECK (status IN ('AWAITING_PAYMENT', 'PAID', 'PROCESSING', 'SHIPPED', 'DELIVERED', 'CANCELED'));

-- An order that is still waiting has no card data yet, and its provider reference is set right after creation.
ALTER TABLE orders ALTER COLUMN payment_transaction_id DROP NOT NULL;
ALTER TABLE orders ALTER COLUMN payment_card_brand DROP NOT NULL;
ALTER TABLE orders ALTER COLUMN payment_card_last4 DROP NOT NULL;

ALTER TABLE orders
    ADD COLUMN payment_provider      VARCHAR(20) NOT NULL DEFAULT 'FAKE',
    ADD COLUMN payment_method        VARCHAR(10) NOT NULL DEFAULT 'CARD'
        CHECK (payment_method IN ('CARD', 'PIX')),
    ADD COLUMN payment_status        VARCHAR(10) NOT NULL DEFAULT 'PAID'
        CHECK (payment_status IN ('PENDING', 'PAID', 'CANCELED', 'REFUNDED')),
    ADD COLUMN payment_pix_code      TEXT,
    ADD COLUMN payment_client_secret VARCHAR(255),
    ADD COLUMN payment_failure       VARCHAR(255),
    ADD COLUMN payment_expires_at    TIMESTAMP;

-- Orders canceled before this migration were refunded at the time.
UPDATE orders SET payment_status = 'REFUNDED' WHERE status = 'CANCELED';

-- A webhook finds its order by the provider reference.
CREATE UNIQUE INDEX uq_orders_payment_ref ON orders (payment_transaction_id) WHERE payment_transaction_id IS NOT NULL;
-- The expiry job only looks at orders that are still waiting.
CREATE INDEX idx_orders_awaiting_payment ON orders (payment_expires_at) WHERE status = 'AWAITING_PAYMENT';

-- Providers deliver each event at least once. The id of every handled event is kept, so a repeat is a no-op.
CREATE TABLE payment_events (
    event_id    VARCHAR(100) PRIMARY KEY,
    provider    VARCHAR(20)  NOT NULL,
    type        VARCHAR(60)  NOT NULL,
    received_at TIMESTAMP    NOT NULL DEFAULT NOW()
);
