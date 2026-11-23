-- A promotion discounts the list price of some products by a percentage, for a period.
-- Prices are computed from it when they are read; nothing is copied onto the variations.
CREATE TABLE promotions (
    id               BIGSERIAL PRIMARY KEY,
    name             VARCHAR(100) NOT NULL,
    discount_percent NUMERIC(5, 2) NOT NULL CHECK (discount_percent > 0 AND discount_percent <= 90),
    starts_at        TIMESTAMP,
    ends_at          TIMESTAMP,
    active           BOOLEAN NOT NULL DEFAULT TRUE,
    -- Optional: every product of this category (case-insensitive) is covered too.
    category         VARCHAR(100),
    created_at       TIMESTAMP NOT NULL DEFAULT NOW(),
    CHECK (starts_at IS NULL OR ends_at IS NULL OR ends_at > starts_at)
);

CREATE TABLE promotion_products (
    promotion_id BIGINT NOT NULL REFERENCES promotions(id) ON DELETE CASCADE,
    product_id   BIGINT NOT NULL REFERENCES products(id) ON DELETE CASCADE,
    PRIMARY KEY (promotion_id, product_id)
);

CREATE INDEX idx_promotions_active_period ON promotions(active, starts_at, ends_at);

-- Orders freeze both prices: what the item costs normally, and what was charged (unit_price).
ALTER TABLE order_items ADD COLUMN list_price NUMERIC(10, 2);
UPDATE order_items SET list_price = unit_price;
ALTER TABLE order_items ALTER COLUMN list_price SET NOT NULL;
ALTER TABLE order_items ADD COLUMN promotion_name VARCHAR(100);
