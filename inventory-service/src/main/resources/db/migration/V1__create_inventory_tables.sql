-- V1__create_inventory_tables.sql
-- Creates the inventory service tables

CREATE EXTENSION IF NOT EXISTS "uuid-ossp";

-- Inventory items table
CREATE TABLE inventory_items (
    id BIGSERIAL PRIMARY KEY,
    sku VARCHAR(100) NOT NULL UNIQUE,
    available_quantity INTEGER NOT NULL CHECK (available_quantity >= 0),
    reserved_quantity INTEGER NOT NULL DEFAULT 0 CHECK (reserved_quantity >= 0),
    description VARCHAR(500)
);

CREATE INDEX idx_inventory_sku ON inventory_items(sku);

-- Inventory reservations table
CREATE TABLE inventory_reservations (
    id UUID PRIMARY KEY DEFAULT uuid_generate_v4(),
    order_id VARCHAR(100) NOT NULL,
    sku VARCHAR(100) NOT NULL,
    quantity INTEGER NOT NULL CHECK (quantity > 0),
    status VARCHAR(20) NOT NULL CHECK (status IN ('RESERVED', 'RELEASED')),
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    released_at TIMESTAMP WITH TIME ZONE
);

CREATE INDEX idx_reservation_order ON inventory_reservations(order_id);
CREATE INDEX idx_reservation_sku ON inventory_reservations(sku);
CREATE INDEX idx_reservation_status ON inventory_reservations(status);
CREATE UNIQUE INDEX idx_reservation_order_sku ON inventory_reservations(order_id, sku);

-- Outbox events table (shared)
CREATE TABLE outbox_events (
    id UUID PRIMARY KEY DEFAULT uuid_generate_v4(),
    event_type VARCHAR(100) NOT NULL,
    event_version INTEGER NOT NULL,
    payload JSONB NOT NULL,
    correlation_id VARCHAR(100),
    aggregate_id VARCHAR(100),
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    published BOOLEAN NOT NULL DEFAULT FALSE,
    published_at TIMESTAMP WITH TIME ZONE,
    status VARCHAR(20) NOT NULL DEFAULT 'PENDING' CHECK (status IN ('PENDING', 'PUBLISHED', 'FAILED', 'DEAD_LETTER')),
    retry_count INTEGER NOT NULL DEFAULT 0,
    last_error TEXT
);

CREATE INDEX idx_outbox_published ON outbox_events(published);
CREATE INDEX idx_outbox_aggregate ON outbox_events(aggregate_id);
CREATE INDEX idx_outbox_created ON outbox_events(created_at);
CREATE INDEX idx_outbox_status ON outbox_events(status);

-- Processed messages table (for idempotent consumption)
CREATE TABLE processed_messages (
    id UUID PRIMARY KEY DEFAULT uuid_generate_v4(),
    consumer_name VARCHAR(100) NOT NULL,
    event_id UUID NOT NULL,
    event_type VARCHAR(100) NOT NULL,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    UNIQUE (consumer_name, event_id)
);

CREATE INDEX idx_processed_event_id ON processed_messages(event_id);
CREATE INDEX idx_processed_created_at ON processed_messages(created_at);

-- Seed initial inventory data
INSERT INTO inventory_items (sku, available_quantity, description) VALUES
    ('SKU-001', 100, 'Widget A'),
    ('SKU-002', 50, 'Widget B'),
    ('SKU-003', 200, 'Widget C'),
    ('OUT_OF_STOCK', 0, 'Intentionally out of stock for testing'),
    ('SKU-004', 75, 'Widget D'),
    ('SKU-005', 30, 'Widget E');