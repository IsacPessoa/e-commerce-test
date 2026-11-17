CREATE TABLE carts (
    id         BIGSERIAL PRIMARY KEY,
    user_id    BIGINT NOT NULL UNIQUE REFERENCES users(id) ON DELETE CASCADE,
    created_at TIMESTAMP NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMP NOT NULL DEFAULT NOW()
);

CREATE TABLE cart_items (
    id                   BIGSERIAL PRIMARY KEY,
    cart_id              BIGINT NOT NULL REFERENCES carts(id) ON DELETE CASCADE,
    product_variation_id BIGINT NOT NULL REFERENCES product_variations(id),
    quantity             INTEGER NOT NULL CHECK (quantity > 0),
    created_at           TIMESTAMP NOT NULL DEFAULT NOW(),
    UNIQUE (cart_id, product_variation_id)
);
