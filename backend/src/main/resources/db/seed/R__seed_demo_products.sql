-- Demo products for local development only (not loaded with the "prod" profile).
INSERT INTO products (sku, name, price)
VALUES
    ('MUG-001', 'Coffee mug', 1200),
    ('TEE-001', 'T-shirt', 2800),
    ('STK-001', 'Sticker pack', 500),
    ('BAG-001', 'Tote bag', 1800)
ON CONFLICT (sku) DO NOTHING;
