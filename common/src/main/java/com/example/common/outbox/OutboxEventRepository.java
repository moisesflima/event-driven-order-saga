package com.example.common.outbox;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Repository for outbox events.
 */
@Repository
public interface OutboxEventRepository extends JpaRepository<OutboxEvent, UUID> {

    /**
     * Find unpublished events ordered by creation time for publishing.
     */
    @Query("SELECT e FROM OutboxEvent e WHERE e.published = false AND e.status != 'DEAD_LETTER' ORDER BY e.createdAt ASC")
    List<OutboxEvent> findUnpublishedEvents(@Param("limit") int limit);

    /**
     * Find events by aggregate ID for debugging.
     */
    List<OutboxEvent> findByAggregateId(String aggregateId);

    /**
     * Find events by correlation ID for tracing.
     */
    List<OutboxEvent> findByCorrelationId(String correlationId);

    /**
     * Count pending events for metrics.
     */
    long countByPublishedFalseAndStatusNot(OutboxStatus status);

    /**
     * Find stale events that have been pending for too long.
     */
    @Query("SELECT e FROM OutboxEvent e WHERE e.published = false AND e.status = 'PENDING' AND e.createdAt < :threshold")
    List<OutboxEvent> findStalePendingEvents(@Param("threshold") Instant threshold);

    /**
     * Find events that failed and are eligible for retry.
     */
    @Query("SELECT e FROM OutboxEvent e WHERE e.status = 'FAILED' AND e.retryCount < :maxRetries")
    List<OutboxEvent> findFailedEventsForRetry(@Param("maxRetries") int maxRetries);

    /**
     * Check if an event with the given ID already exists (idempotency).
     */
    Optional<OutboxEvent> findById(UUID id);
}