package com.example.common.idempotency;

import com.example.common.event.DomainEvent;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.transaction.annotation.Transactional;

import java.util.Optional;

/**
 * Base implementation of idempotent consumer.
 * Uses a processed_messages table to track which events have been handled.
 */
public abstract class AbstractIdempotentConsumer<T extends DomainEvent> implements IdempotentConsumer<T> {

    private static final Logger log = LoggerFactory.getLogger(AbstractIdempotentConsumer.class);

    private final ProcessedMessageRepository processedMessageRepository;

    protected AbstractIdempotentConsumer(ProcessedMessageRepository processedMessageRepository) {
        this.processedMessageRepository = processedMessageRepository;
    }

    @Override
    @Transactional
    public final boolean consume(T event) {
        String consumerName = getConsumerName();
        UUID eventId = event.getEventId();

        // Check if already processed
        Optional<ProcessedMessage> existing = processedMessageRepository.findByConsumerNameAndEventId(consumerName, eventId);
        if (existing.isPresent()) {
            log.debug("Duplicate event {} ignored by consumer {}", eventId, consumerName);
            return false;
        }

        // Process the event
        try {
            doConsume(event);
        } catch (Exception e) {
            log.error("Error processing event {} in consumer {}: {}", eventId, consumerName, e.getMessage(), e);
            throw e;
        }

        // Record as processed
        ProcessedMessage processed = new ProcessedMessage(consumerName, eventId, event.getEventType());
        processedMessageRepository.save(processed);

        log.debug("Event {} processed by consumer {}", eventId, consumerName);
        return true;
    }

    /**
     * Actual event processing logic. Override in subclasses.
     */
    protected abstract void doConsume(T event);
}