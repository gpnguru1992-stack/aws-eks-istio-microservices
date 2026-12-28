CREATE TABLE IF NOT EXISTS products (
    id UUID PRIMARY KEY,
    sku VARCHAR(64) NOT NULL UNIQUE,
    name VARCHAR(160) NOT NULL,
    description VARCHAR(1000),
    category VARCHAR(80) NOT NULL,
    price NUMERIC(12, 2) NOT NULL,
    currency VARCHAR(3) NOT NULL,
    active BOOLEAN NOT NULL DEFAULT TRUE,
    created_at TIMESTAMPTZ NOT NULL
);

CREATE INDEX IF NOT EXISTS idx_products_category_active ON products(category, active);

INSERT INTO products (id, sku, name, description, category, price, currency, active, created_at)
VALUES
    ('11111111-1111-1111-1111-111111111111', 'EKS-LAPTOP-01', 'Cloud Native Workstation 16', 'Developer laptop tuned for Kubernetes workloads', 'Hardware', 1899.00, 'USD', TRUE, NOW()),
    ('22222222-2222-2222-2222-222222222222', 'EKS-KEYB-02', 'Mechanical Dev Keyboard', 'Low-profile tactile keyboard', 'Accessories', 169.00, 'USD', TRUE, NOW())
ON CONFLICT (sku) DO NOTHING;
