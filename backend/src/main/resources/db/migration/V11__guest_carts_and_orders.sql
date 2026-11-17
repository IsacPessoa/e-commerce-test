-- Guest (not logged in) carts: owned by a secret token instead of a user. Only the SHA-256 of the token is stored.
ALTER TABLE carts ALTER COLUMN user_id DROP NOT NULL;
ALTER TABLE carts ADD COLUMN guest_token_hash VARCHAR(64) UNIQUE;
ALTER TABLE carts ADD CONSTRAINT chk_cart_has_one_owner CHECK ((user_id IS NULL) <> (guest_token_hash IS NULL));
-- Used by the cleanup of abandoned guest carts.
CREATE INDEX idx_carts_guest_updated ON carts(updated_at) WHERE user_id IS NULL;

-- Guest orders: no user, but always a name and an e-mail to reach the customer.
ALTER TABLE orders ALTER COLUMN user_id DROP NOT NULL;
ALTER TABLE orders ADD COLUMN guest_name VARCHAR(255);
ALTER TABLE orders ADD COLUMN guest_email VARCHAR(255);
ALTER TABLE orders ADD CONSTRAINT chk_order_has_customer
    CHECK (user_id IS NOT NULL OR (guest_name IS NOT NULL AND guest_email IS NOT NULL));
CREATE INDEX idx_orders_guest_email ON orders(guest_email) WHERE guest_email IS NOT NULL;
