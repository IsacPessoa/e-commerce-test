INSERT INTO coupons (code, discount_type, discount_value, min_order_value, expires_at, max_uses)
VALUES
    ('WELCOME10', 'PERCENTAGE', 10, 0,   NULL, NULL),
    ('MENOS20',   'FIXED',      20, 100, NULL, NULL),
    ('EXPIRADO',  'PERCENTAGE', 50, 0,   NOW() - INTERVAL '1 day', NULL),
    ('ESGOTADO',  'FIXED',      10, 0,   NULL, 0);
