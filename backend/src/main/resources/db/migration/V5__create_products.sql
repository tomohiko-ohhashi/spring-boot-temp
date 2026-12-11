-- Sample catalog for the cart example. Products are permanent data, so they live in PostgreSQL;
-- carts are short-lived and live in Valkey (see CartService).
CREATE TABLE products (
    id         uuid         PRIMARY KEY DEFAULT uuidv7(),
    sku        varchar(64)  NOT NULL UNIQUE,
    name       varchar(200) NOT NULL,
    -- In the currency's smallest unit (yen, cents, ...), so prices are exact integers.
    price      integer      NOT NULL CHECK (price >= 0),
    -- false: not for sale any more. Products are never deleted, so old carts and orders can
    -- still point at them.
    active     boolean      NOT NULL DEFAULT true,
    created_at timestamptz  NOT NULL DEFAULT now(),
    updated_at timestamptz  NOT NULL DEFAULT now(),
    version    bigint       NOT NULL DEFAULT 0
);

COMMENT ON TABLE products IS 'Sample catalog for the cart (carts themselves live in Valkey)';
COMMENT ON COLUMN products.price IS 'In the smallest currency unit (yen, cents)';
COMMENT ON COLUMN products.active IS 'false: no longer for sale (products are never deleted)';
COMMENT ON COLUMN products.version IS 'Optimistic locking counter';
