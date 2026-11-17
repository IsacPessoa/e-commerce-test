CREATE TABLE product_images (
    id         BIGSERIAL PRIMARY KEY,
    product_id BIGINT       NOT NULL REFERENCES products(id) ON DELETE CASCADE,
    file_key   VARCHAR(100) NOT NULL UNIQUE,
    position   INTEGER      NOT NULL DEFAULT 0,
    alt_text   VARCHAR(255),
    created_at TIMESTAMP    NOT NULL DEFAULT NOW()
);

CREATE INDEX idx_product_images_product ON product_images(product_id, position);
