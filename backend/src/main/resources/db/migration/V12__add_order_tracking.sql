-- Shipment data, filled by the admin when the order is dispatched.
ALTER TABLE orders ADD COLUMN carrier       VARCHAR(50);
ALTER TABLE orders ADD COLUMN tracking_code VARCHAR(50);
ALTER TABLE orders ADD COLUMN tracking_url  VARCHAR(500);
ALTER TABLE orders ADD CONSTRAINT chk_order_tracking_pair CHECK ((carrier IS NULL) = (tracking_code IS NULL));
