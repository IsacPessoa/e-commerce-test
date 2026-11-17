ALTER TABLE product_variations
    ADD CONSTRAINT chk_variation_stock_non_negative CHECK (stock_quantity >= 0);

CREATE TABLE stock_movements (
    id                   BIGSERIAL PRIMARY KEY,
    product_variation_id BIGINT NOT NULL REFERENCES product_variations(id),
    delta                INTEGER NOT NULL CHECK (delta <> 0),
    balance_after        INTEGER NOT NULL CHECK (balance_after >= 0),
    reason               VARCHAR(20) NOT NULL
        CHECK (reason IN ('INITIAL', 'RESTOCK', 'CORRECTION', 'LOSS', 'SALE', 'CANCELLATION')),
    note                 VARCHAR(255),
    order_id             BIGINT REFERENCES orders(id) ON DELETE SET NULL,
    created_by           BIGINT REFERENCES users(id) ON DELETE SET NULL,
    created_at           TIMESTAMP NOT NULL DEFAULT NOW()
);

CREATE INDEX idx_stock_movements_variation ON stock_movements(product_variation_id, id DESC);
CREATE INDEX idx_stock_movements_order ON stock_movements(order_id);

INSERT INTO stock_movements (product_variation_id, delta, balance_after, reason, note)
SELECT id, stock_quantity, stock_quantity, 'INITIAL', 'Balance when stock tracking was introduced'
FROM product_variations
WHERE stock_quantity > 0;
