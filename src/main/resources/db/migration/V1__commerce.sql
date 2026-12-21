-- Versioned migration: constraints protect data even outside MVC validation.
CREATE TABLE products (
    id uuid PRIMARY KEY,
    sku varchar(32) NOT NULL UNIQUE,
    name varchar(120) NOT NULL,
    price numeric(12,2) NOT NULL CHECK (price > 0),
    stock integer NOT NULL CHECK (stock >= 0)
);

-- A unique request key is a durable idempotency gate, not just a cache.
CREATE TABLE orders (
    id uuid PRIMARY KEY,
    request_key varchar(80) NOT NULL UNIQUE,
    fingerprint text NOT NULL,
    customer_ref varchar(80) NOT NULL,
    total numeric(18,2) NOT NULL CHECK (total >= 0)
);

CREATE TABLE order_lines (
    order_id uuid NOT NULL REFERENCES orders(id),
    product_id uuid NOT NULL REFERENCES products(id),
    quantity integer NOT NULL CHECK (quantity > 0),
    unit_price numeric(12,2) NOT NULL CHECK (unit_price > 0),
    PRIMARY KEY (order_id, product_id)
);
