package com.example.common.idempotency;

import com.example.common.event.DomainEvent;
import org.springframework.transaction.annotation.Transactional;

/**
 * Interface for idempotent event consumers.
 * Implementations must ensure that processing the same event multiple times
 * does not cause duplicate side effects.
 */
public interface IdempotentConsumer<T extends DomainEvent> {

    /**
     * Processes the event if it hasn't been processed before.
     * Returns true if the event was processed, false if it was a duplicate.
     *
     * @param event the event to process
     * @return true if processed, false if duplicate
     */
    @Transactional
    boolean consume(T event);

    /**
     * Returns the name of this consumer, used for idempotency tracking.
     */
    String getConsumerName();
}