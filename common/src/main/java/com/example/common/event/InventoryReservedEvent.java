package com.example.common.event;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonProperty;
import com.fasterxml.jackson.databind.annotation.JsonDeserialize;
import com.fasterxml.jackson.databind.annotation.JsonSerialize;
import com.fasterxml.jackson.datatype.jsr310.deser.InstantDeserializer;
import com.fasterxml.jackson.datatype.jsr310.ser.InstantSerializer;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

/**
 * Event published when inventory is successfully reserved.
 */
public final class InventoryReservedEvent extends DomainEvent {

    public static final String EVENT_TYPE = "InventoryReserved";
    public static final int EVENT_VERSION = 1;

    @JsonCreator
    public InventoryReservedEvent(
        @JsonProperty("eventId") UUID eventId,
        @JsonProperty("eventVersion") int eventVersion,
        @JsonProperty("occurredAt") @JsonDeserialize(using = InstantDeserializer.class) @JsonSerialize(using = InstantSerializer.class) Instant occurredAt,
        @JsonProperty("correlationId") String correlationId,
        @JsonProperty("aggregateId") String aggregateId,
        @JsonProperty("payload") @Valid @NotNull InventoryReservedPayload payload
    ) {
        super(eventId, EVENT_TYPE, eventVersion, occurredAt, correlationId, aggregateId, payload);
        if (eventVersion != EVENT_VERSION) {
            throw new IllegalArgumentException("Unsupported event version: " + eventVersion);
        }
        if (!EVENT_TYPE.equals(payload.eventType())) {
            throw new IllegalArgumentException("Payload eventType mismatch: expected " + EVENT_TYPE + ", got " + payload.eventType());
        }
    }

    public InventoryReservedEvent(UUID eventId, Instant occurredAt, String correlationId,
                                  String aggregateId, InventoryReservedPayload payload) {
        this(eventId, EVENT_VERSION, occurredAt, correlationId, aggregateId, payload);
    }

    private InventoryReservedEvent(UUID eventId, int eventVersion, Instant occurredAt,
                                   String correlationId, String aggregateId, InventoryReservedPayload payload) {
        super(eventId, EVENT_TYPE, eventVersion, occurredAt, correlationId, aggregateId, payload);
    }

    public InventoryReservedPayload getInventoryReservedPayload() {
        return (InventoryReservedPayload) getPayload();
    }

    public static InventoryReservedEvent create(String correlationId, String aggregateId, InventoryReservedPayload payload) {
        return new InventoryReservedEvent(UUID.randomUUID(), Instant.now(), correlationId, aggregateId, payload);
    }

    @Override
    public boolean equals(Object o) {
        if (!super.equals(o)) return false;
        return getClass() == o.getClass();
    }

    @Override
    public int hashCode() {
        return super.hashCode();
    }
}