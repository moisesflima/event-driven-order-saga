package com.example.common.idempotency;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.Table;
import jakarta.validation.constraints.NotNull;
import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

/**
 * JPA entity for tracking processed messages to ensure idempotent consumption.
 * The unique constraint on (consumer_name, event_id) prevents duplicate processing.
 */
@Entity
@Table(name = "processed_messages", indexes = {
    @Index(name = "idx_processed_consumer_event", columnList = "consumer_name, event_id", unique = true),
    @Index(name = "idx_processed_event_id", columnList = "event_id"),
    @Index(name = "idx_processed_created_at", columnList = "created_at")
})
public class ProcessedMessage {

    @Id
    @Column(name = "id", nullable = false, updatable = false, columnDefinition = "uuid")
    private UUID id;

    @NotNull
    @Column(name = "consumer_name", nullable = false, length = 100)
    private String consumerName;

    @NotNull
    @Column(name = "event_id", nullable = false, columnDefinition = "uuid")
    private UUID eventId;

    @NotNull
    @Column(name = "event_type", nullable = false, length = 100)
    private String eventType;

    @NotNull
    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    protected ProcessedMessage() {
        // JPA required
    }

    public ProcessedMessage(String consumerName, UUID eventId, String eventType) {
        this.id = UUID.randomUUID();
        this.consumerName = consumerName;
        this.eventId = eventId;
        this.eventType = eventType;
        this.createdAt = Instant.now();
    }

    public UUID getId() {
        return id;
    }

    public String getConsumerName() {
        return consumerName;
    }

    public UUID getEventId() {
        return eventId;
    }

    public String getEventType() {
        return eventType;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        ProcessedMessage that = (ProcessedMessage) o;
        return Objects.equals(consumerName, that.consumerName) && Objects.equals(eventId, that.eventId);
    }

    @Override
    public int hashCode() {
        return Objects.hash(consumerName, eventId);
    }

    @Override
    public String toString() {
        return "ProcessedMessage{" +
               "id=" + id +
               ", consumerName='" + consumerName + '\'' +
               ", eventId=" + eventId +
               ", eventType='" + eventType + '\'' +
               ", createdAt=" + createdAt +
               '}';
    }
}