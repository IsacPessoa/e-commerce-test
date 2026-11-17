CREATE TABLE coupons (
    id              BIGSERIAL PRIMARY KEY,
    code            VARCHAR(50) NOT NULL UNIQUE,
    discount_type   VARCHAR(20) NOT NULL CHECK (discount_type IN ('PERCENTAGE', 'FIXED')),
    discount_value  NUMERIC(10, 2) NOT NULL CHECK (discount_value > 0),
    min_order_value NUMERIC(10, 2) NOT NULL DEFAULT 0,
    starts_at       TIMESTAMP,
    expires_at      TIMESTAMP,
    max_uses        INTEGER,
    used_count      INTEGER NOT NULL DEFAULT 0,
    active          BOOLEAN NOT NULL DEFAULT TRUE,
    created_at      TIMESTAMP NOT NULL DEFAULT NOW(),
    CHECK (discount_type <> 'PERCENTAGE' OR discount_value <= 100)
);

ALTER TABLE carts ADD COLUMN coupon_id BIGINT REFERENCES coupons(id) ON DELETE SET NULL;
