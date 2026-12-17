CREATE TABLE delivery_callback_outbox (
    id UUID PRIMARY KEY,
    order_id VARCHAR(120) NOT NULL,
    target_status VARCHAR(40) NOT NULL,
    status VARCHAR(20) NOT NULL DEFAULT 'pending',
    attempts INTEGER NOT NULL DEFAULT 0,
    last_error VARCHAR(4000),
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    delivered_at TIMESTAMP WITH TIME ZONE,
    CONSTRAINT chk_delivery_callback_outbox_status CHECK (status IN ('pending', 'delivered'))
);

CREATE INDEX idx_delivery_callback_outbox_pending
    ON delivery_callback_outbox (status, created_at);
CREATE INDEX idx_delivery_callback_outbox_order
    ON delivery_callback_outbox (order_id, target_status, status);
