ALTER TABLE delivery_order
    ADD COLUMN store_id UUID;

CREATE INDEX idx_delivery_order_store ON delivery_order (store_id, created_at DESC);
