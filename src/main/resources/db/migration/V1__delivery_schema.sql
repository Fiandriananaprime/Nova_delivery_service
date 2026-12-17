CREATE TABLE delivery_agent (
    id UUID PRIMARY KEY,
    name VARCHAR(200) NOT NULL,
    phone VARCHAR(50),
    status VARCHAR(32) NOT NULL,
    vehicle VARCHAR(200),
    last_latitude DOUBLE PRECISION,
    last_longitude DOUBLE PRECISION,
    last_accuracy DOUBLE PRECISION,
    last_speed DOUBLE PRECISION,
    last_heading DOUBLE PRECISION,
    last_location_at TIMESTAMP WITH TIME ZONE,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL,
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL
);

CREATE INDEX idx_delivery_agent_status ON delivery_agent (status);

CREATE TABLE delivery_order (
    order_id VARCHAR(120) PRIMARY KEY,
    buyer_id UUID,
    assigned_agent_id UUID,
    status VARCHAR(32) NOT NULL,
    pending_reason VARCHAR(32),
    estimated_delivery TIMESTAMP WITH TIME ZONE,
    current_latitude DOUBLE PRECISION,
    current_longitude DOUBLE PRECISION,
    current_accuracy DOUBLE PRECISION,
    current_speed DOUBLE PRECISION,
    current_heading DOUBLE PRECISION,
    current_location_at TIMESTAMP WITH TIME ZONE,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL,
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL
);

CREATE INDEX idx_delivery_order_agent ON delivery_order (assigned_agent_id);
CREATE INDEX idx_delivery_order_agent_status ON delivery_order (assigned_agent_id, status);
CREATE INDEX idx_delivery_order_buyer ON delivery_order (buyer_id);

CREATE TABLE delivery_event (
    id UUID PRIMARY KEY,
    order_id VARCHAR(120) NOT NULL,
    delivery_id UUID,
    actor_id UUID,
    type VARCHAR(40) NOT NULL,
    status VARCHAR(32),
    pending_reason VARCHAR(32),
    message VARCHAR(2000),
    latitude DOUBLE PRECISION,
    longitude DOUBLE PRECISION,
    accuracy DOUBLE PRECISION,
    speed DOUBLE PRECISION,
    heading DOUBLE PRECISION,
    location_at TIMESTAMP WITH TIME ZONE,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL
);

CREATE INDEX idx_delivery_event_order_created ON delivery_event (order_id, created_at);

CREATE TABLE delivery_location (
    id UUID PRIMARY KEY,
    order_id VARCHAR(120) NOT NULL,
    latitude DOUBLE PRECISION NOT NULL,
    longitude DOUBLE PRECISION NOT NULL,
    accuracy DOUBLE PRECISION,
    speed DOUBLE PRECISION,
    heading DOUBLE PRECISION,
    recorded_at TIMESTAMP WITH TIME ZONE NOT NULL
);

CREATE INDEX idx_delivery_location_order_recorded ON delivery_location (order_id, recorded_at);
