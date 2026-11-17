CREATE TABLE orders (
    id                     BIGSERIAL PRIMARY KEY,
    user_id                BIGINT NOT NULL REFERENCES users(id),
    status                 VARCHAR(20) NOT NULL
        CHECK (status IN ('PAID', 'PROCESSING', 'SHIPPED', 'DELIVERED', 'CANCELED')),

    coupon_code            VARCHAR(50),
    subtotal               NUMERIC(10, 2) NOT NULL,
    discount               NUMERIC(10, 2) NOT NULL DEFAULT 0,
    shipping_method        VARCHAR(20) NOT NULL CHECK (shipping_method IN ('ECONOMICO', 'EXPRESSO')),
    shipping_price         NUMERIC(10, 2) NOT NULL,
    shipping_days          INTEGER NOT NULL,
    total                  NUMERIC(10, 2) NOT NULL,

    ship_recipient         VARCHAR(255) NOT NULL,
    ship_cep               VARCHAR(8) NOT NULL,
    ship_street            VARCHAR(255) NOT NULL,
    ship_number            VARCHAR(20) NOT NULL,
    ship_complement        VARCHAR(100),
    ship_neighborhood      VARCHAR(100) NOT NULL,
    ship_city              VARCHAR(100) NOT NULL,
    ship_state             VARCHAR(2) NOT NULL,

    payment_transaction_id VARCHAR(100) NOT NULL,
    payment_card_brand     VARCHAR(20) NOT NULL,
    payment_card_last4     VARCHAR(4) NOT NULL,

    created_at             TIMESTAMP NOT NULL DEFAULT NOW(),
    updated_at             TIMESTAMP NOT NULL DEFAULT NOW()
);

CREATE INDEX idx_orders_user_id ON orders(user_id);

CREATE TABLE order_items (
    id                   BIGSERIAL PRIMARY KEY,
    order_id             BIGINT NOT NULL REFERENCES orders(id) ON DELETE CASCADE,
    product_variation_id BIGINT NOT NULL REFERENCES product_variations(id),
    product_name         VARCHAR(255) NOT NULL,
    sku                  VARCHAR(50) NOT NULL,
    size                 VARCHAR(20),
    color                VARCHAR(50),
    unit_price           NUMERIC(10, 2) NOT NULL,
    quantity             INTEGER NOT NULL CHECK (quantity > 0)
);

CREATE INDEX idx_order_items_order_id ON order_items(order_id);

CREATE TABLE order_status_history (
    id         BIGSERIAL PRIMARY KEY,
    order_id   BIGINT NOT NULL REFERENCES orders(id) ON DELETE CASCADE,
    status     VARCHAR(20) NOT NULL,
    note       VARCHAR(255),
    created_at TIMESTAMP NOT NULL DEFAULT NOW()
);

CREATE INDEX idx_order_status_history_order_id ON order_status_history(order_id);
