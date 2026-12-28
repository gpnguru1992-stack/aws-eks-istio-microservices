CREATE TABLE IF NOT EXISTS inventory_items (
    product_id UUID PRIMARY KEY,
    available_quantity INT NOT NULL,
    reserved_quantity INT NOT NULL DEFAULT 0,
    version BIGINT NOT NULL DEFAULT 0,
    updated_at TIMESTAMPTZ NOT NULL
);

CREATE TABLE IF NOT EXISTS inventory_reservations (
    id UUID PRIMARY KEY,
    order_id UUID NOT NULL,
    product_id UUID NOT NULL,
    quantity INT NOT NULL,
    status VARCHAR(32) NOT NULL,
    created_at TIMESTAMPTZ NOT NULL
);

CREATE INDEX IF NOT EXISTS idx_inventory_reservations_order_id ON inventory_reservations(order_id);

INSERT INTO inventory_items (product_id, available_quantity, reserved_quantity, version, updated_at)
VALUES
    ('11111111-1111-1111-1111-111111111111', 50, 0, 0, NOW()),
    ('22222222-2222-2222-2222-222222222222', 120, 0, 0, NOW())
ON CONFLICT (product_id) DO NOTHING;
