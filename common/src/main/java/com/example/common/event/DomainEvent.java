package com.example.common.event;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonProperty;
import com.fasterxml.jackson.databind.annotation.JsonDeserialize;
import com.fasterxml.jackson.databind.annotation.JsonSerialize;
import com.fasterxml.jackson.datatype.jsr310.deser.InstantDeserializer;
import com.fasterxml.jackson.datatype.jsr310.ser.InstantSerializer;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import java.io.Serializable;
import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

/**
 * Base class for all domain events in the system.
 * Events are immutable and carry metadata for tracing, correlation, and versioning.
 */
public abstract class DomainEvent implements Serializable {

    @NotNull
    private final UUID eventId;

    @NotBlank
    private final String eventType;

    @NotNull
    private final int eventVersion;

    @NotNull
    @JsonSerialize(using = InstantSerializer.class)
    @JsonDeserialize(using = InstantDeserializer.class)
    private final Instant occurredAt;

    @NotBlank
    private final String correlationId;

    @NotBlank
    private final String aggregateId;

    @NotNull
    private final EventPayload payload;

    protected DomainEvent(UUID eventId, String eventType, int eventVersion,
                          Instant occurredAt, String correlationId,
                          String aggregateId, EventPayload payload) {
        this.eventId = Objects.requireNonNull(eventId, "eventId cannot be null");
        this.eventType = Objects.requireNonNull(eventType, "eventType cannot be null");
        this.eventVersion = eventVersion;
        this.occurredAt = Objects.requireNonNull(occurredAt, "occurredAt cannot be null");
        this.correlationId = Objects.requireNonNull(correlationId, "correlationId cannot be null");
        this.aggregateId = Objects.requireNonNull(aggregateId, "aggregateId cannot be null");
        this.payload = Objects.requireNonNull(payload, "payload cannot be null");
    }

    @JsonCreator
    protected DomainEvent(@JsonProperty("eventId") UUID eventId,
                          @JsonProperty("eventType") String eventType,
                          @JsonProperty("eventVersion") int eventVersion,
                          @JsonProperty("occurredAt") Instant occurredAt,
                          @JsonProperty("correlationId") String correlationId,
                          @JsonProperty("aggregateId") String aggregateId,
                          @JsonProperty("payload") EventPayload payload) {
        this(eventId, eventType, eventVersion, occurredAt, correlationId, aggregateId, payload);
    }

    public UUID getEventId() {
        return eventId;
    }

    public String getEventType() {
        return eventType;
    }

    public int getEventVersion() {
        return eventVersion;
    }

    public Instant getOccurredAt() {
        return occurredAt;
    }

    public String getCorrelationId() {
        return correlationId;
    }

    public String getAggregateId() {
        return aggregateId;
    }

    public EventPayload getPayload() {
        return payload;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        DomainEvent that = (DomainEvent) o;
        return eventVersion == that.eventVersion &&
               Objects.equals(eventId, that.eventId) &&
               Objects.equals(eventType, that.eventType) &&
               Objects.equals(occurredAt, that.occurredAt) &&
               Objects.equals(correlationId, that.correlationId) &&
               Objects.equals(aggregateId, that.aggregateId) &&
               Objects.equals(payload, that.payload);
    }

    @Override
    public int hashCode() {
        return Objects.hash(eventId, eventType, eventVersion, occurredAt, correlationId, aggregateId, payload);
    }

    @Override
    public String toString() {
        return "DomainEvent{" +
               "eventId=" + eventId +
               ", eventType='" + eventType + '\'' +
               ", eventVersion=" + eventVersion +
               ", occurredAt=" + occurredAt +
               ", correlationId='" + correlationId + '\'' +
               ", aggregateId='" + aggregateId + '\'' +
               ", payload=" + payload +
               '}';
    }
}