-- Sample catalog for the cart example. Products are permanent data, so they live in PostgreSQL;
-- carts are short-lived and live in Valkey (see CartService).
CREATE TABLE products (
    id         uuid         PRIMARY KEY DEFAULT uuidv7(),
    sku        varchar(64)  NOT NULL UNIQUE,
    name       varchar(200) NOT NULL,
    -- In the currency's smallest unit (yen, cents, ...), so prices are exact integers.
    price      integer      NOT NULL CHECK (price >= 0),
    active     boolean      NOT NULL DEFAULT true,
    created_at timestamptz  NOT NULL DEFAULT now()
);

COMMENT ON TABLE products IS 'Sample catalog for the cart (carts themselves live in Valkey)';
COMMENT ON COLUMN products.price IS 'In the smallest currency unit (yen, cents)';
