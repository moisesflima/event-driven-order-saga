package com.example.common.outbox;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.Table;
import jakarta.validation.constraints.NotNull;
import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

/**
 * JPA entity representing an event in the transactional outbox.
 * Events are written to this table within the same database transaction as the business logic.
 * A separate publisher process reads unpublished events and sends them to the message broker.
 */
@Entity
@Table(name = "outbox_events", indexes = {
    @Index(name = "idx_outbox_published", columnList = "published"),
    @Index(name = "idx_outbox_aggregate", columnList = "aggregate_id"),
    @Index(name = "idx_outbox_created", columnList = "created_at")
})
public class OutboxEvent {

    @Id
    @Column(name = "id", nullable = false, updatable = false, columnDefinition = "uuid")
    private UUID id;

    @NotNull
    @Column(name = "event_type", nullable = false, length = 100)
    private String eventType;

    @NotNull
    @Column(name = "event_version", nullable = false)
    private int eventVersion;

    @NotNull
    @Column(name = "payload", nullable = false, columnDefinition = "jsonb")
    private String payload;

    @Column(name = "correlation_id", length = 100)
    private String correlationId;

    @Column(name = "aggregate_id", length = 100)
    private String aggregateId;

    @NotNull
    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @NotNull
    @Column(name = "published", nullable = false)
    private boolean published;

    @Column(name = "published_at")
    private Instant publishedAt;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 20)
    private OutboxStatus status;

    @Column(name = "retry_count", nullable = false)
    private int retryCount;

    @Column(name = "last_error", columnDefinition = "text")
    private String lastError;

    protected OutboxEvent() {
        // JPA required
    }

    @JsonCreator
    public OutboxEvent(
        @JsonProperty("id") UUID id,
        @JsonProperty("eventType") String eventType,
        @JsonProperty("eventVersion") int eventVersion,
        @JsonProperty("payload") String payload,
        @JsonProperty("correlationId") String correlationId,
        @JsonProperty("aggregateId") String aggregateId,
        @JsonProperty("createdAt") Instant createdAt,
        @JsonProperty("published") boolean published,
        @JsonProperty("publishedAt") Instant publishedAt,
        @JsonProperty("status") OutboxStatus status,
        @JsonProperty("retryCount") int retryCount,
        @JsonProperty("lastError") String lastError
    ) {
        this.id = id;
        this.eventType = eventType;
        this.eventVersion = eventVersion;
        this.payload = payload;
        this.correlationId = correlationId;
        this.aggregateId = aggregateId;
        this.createdAt = createdAt;
        this.published = published;
        this.publishedAt = publishedAt;
        this.status = status;
        this.retryCount = retryCount;
        this.lastError = lastError;
    }

    private OutboxEvent(Builder builder) {
        this.id = builder.id;
        this.eventType = builder.eventType;
        this.eventVersion = builder.eventVersion;
        this.payload = builder.payload;
        this.correlationId = builder.correlationId;
        this.aggregateId = builder.aggregateId;
        this.createdAt = builder.createdAt;
        this.published = false;
        this.publishedAt = null;
        this.status = OutboxStatus.PENDING;
        this.retryCount = 0;
        this.lastError = null;
    }

    public UUID getId() {
        return id;
    }

    public String getEventType() {
        return eventType;
    }

    public int getEventVersion() {
        return eventVersion;
    }

    public String getPayload() {
        return payload;
    }

    public String getCorrelationId() {
        return correlationId;
    }

    public String getAggregateId() {
        return aggregateId;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public boolean isPublished() {
        return published;
    }

    public Instant getPublishedAt() {
        return publishedAt;
    }

    public OutboxStatus getStatus() {
        return status;
    }

    public int getRetryCount() {
        return retryCount;
    }

    public String getLastError() {
        return lastError;
    }

    public void markAsPublished(Instant publishedAt) {
        this.published = true;
        this.publishedAt = publishedAt;
        this.status = OutboxStatus.PUBLISHED;
    }

    public void markAsFailed(String error) {
        this.retryCount++;
        this.lastError = error;
        this.status = OutboxStatus.FAILED;
    }

    public void resetForRetry() {
        this.status = OutboxStatus.PENDING;
        this.lastError = null;
    }

    public static Builder builder() {
        return new Builder();
    }

    public static class Builder {
        private UUID id = UUID.randomUUID();
        private String eventType;
        private int eventVersion;
        private String payload;
        private String correlationId;
        private String aggregateId;
        private Instant createdAt = Instant.now();

        public Builder id(UUID id) {
            this.id = id;
            return this;
        }

        public Builder eventType(String eventType) {
            this.eventType = eventType;
            return this;
        }

        public Builder eventVersion(int eventVersion) {
            this.eventVersion = eventVersion;
            return this;
        }

        public Builder payload(String payload) {
            this.payload = payload;
            return this;
        }

        public Builder correlationId(String correlationId) {
            this.correlationId = correlationId;
            return this;
        }

        public Builder aggregateId(String aggregateId) {
            this.aggregateId = aggregateId;
            return this;
        }

        public Builder createdAt(Instant createdAt) {
            this.createdAt = createdAt;
            return this;
        }

        public OutboxEvent build() {
            return new OutboxEvent(this);
        }
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        OutboxEvent that = (OutboxEvent) o;
        return Objects.equals(id, that.id);
    }

    @Override
    public int hashCode() {
        return Objects.hash(id);
    }

    @Override
    public String toString() {
        return "OutboxEvent{" +
               "id=" + id +
               ", eventType='" + eventType + '\'' +
               ", eventVersion=" + eventVersion +
               ", correlationId='" + correlationId + '\'' +
               ", aggregateId='" + aggregateId + '\'' +
               ", createdAt=" + createdAt +
               ", published=" + published +
               ", status=" + status +
               ", retryCount=" + retryCount +
               '}';
    }
}