package com.example.common.outbox;

import com.example.common.event.DomainEvent;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.support.SendResult;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;
import java.util.concurrent.CompletableFuture;

/**
 * Publishes outbox events to Kafka.
 * This component reads unpublished events from the outbox table and sends them to the message broker.
 * It marks events as published only after receiving confirmation from the broker.
 */
@Component
public class OutboxPublisher {

    private static final Logger log = LoggerFactory.getLogger(OutboxPublisher.class);

    private final OutboxEventRepository outboxRepository;
    private final KafkaTemplate<String, String> kafkaTemplate;
    private final ObjectMapper objectMapper;
    private final OutboxPublisherProperties properties;

    public OutboxPublisher(OutboxEventRepository outboxRepository,
                           KafkaTemplate<String, String> kafkaTemplate,
                           ObjectMapper objectMapper,
                           OutboxPublisherProperties properties) {
        this.outboxRepository = outboxRepository;
        this.kafkaTemplate = kafkaTemplate;
        this.objectMapper = objectMapper;
        this.properties = properties;
    }

    /**
     * Publishes a domain event by writing it to the outbox table.
     * This method should be called within the same transaction as the business logic.
     */
    @Transactional
    public void publish(DomainEvent event) {
        try {
            String payload = objectMapper.writeValueAsString(event);
            OutboxEvent outboxEvent = OutboxEvent.builder()
                .id(event.getEventId())
                .eventType(event.getEventType())
                .eventVersion(event.getEventVersion())
                .payload(payload)
                .correlationId(event.getCorrelationId())
                .aggregateId(event.getAggregateId())
                .build();
            outboxRepository.save(outboxEvent);
            log.debug("Event {} written to outbox with ID {}", event.getEventType(), event.getEventId());
        } catch (JsonProcessingException e) {
            log.error("Failed to serialize event {}: {}", event.getEventType(), e.getMessage(), e);
            throw new OutboxException("Failed to serialize event: " + event.getEventType(), e);
        }
    }

    /**
     * Processes pending outbox events and publishes them to Kafka.
     * This method is called periodically by a scheduler.
     */
    @Transactional
    public void publishPendingEvents() {
        List<OutboxEvent> events = outboxRepository.findUnpublishedEvents(properties.getBatchSize());
        if (events.isEmpty()) {
            return;
        }

        log.info("Publishing {} pending outbox events", events.size());

        for (OutboxEvent event : events) {
            try {
                publishEvent(event);
            } catch (Exception e) {
                log.error("Failed to publish event {}: {}", event.getId(), e.getMessage(), e);
                event.markAsFailed(e.getMessage());
                outboxRepository.save(event);
            }
        }
    }

    private void publishEvent(OutboxEvent event) {
        String topic = properties.getTopicMapping().getOrDefault(event.getEventType(), properties.getDefaultTopic());
        String key = event.getAggregateId();

        CompletableFuture<SendResult<String, String>> future = kafkaTemplate.send(topic, key, event.getPayload());

        try {
            future.get(properties.getSendTimeoutSeconds(), java.util.concurrent.TimeUnit.SECONDS);
            event.markAsPublished(Instant.now());
            outboxRepository.save(event);
            log.debug("Event {} published to topic {} with key {}", event.getId(), topic, key);
        } catch (Exception e) {
            throw new OutboxException("Failed to send event to Kafka: " + e.getMessage(), e);
        }
    }

    /**
     * Retries failed events that haven't exceeded max retries.
     */
    @Transactional
    public void retryFailedEvents() {
        List<OutboxEvent> events = outboxRepository.findFailedEventsForRetry(properties.getMaxRetries());
        if (events.isEmpty()) {
            return;
        }

        log.info("Retrying {} failed outbox events", events.size());

        for (OutboxEvent event : events) {
            event.resetForRetry();
            outboxRepository.save(event);
        }
    }

    /**
     * Moves events that have exceeded max retries to dead letter status.
     */
    @Transactional
    public void moveToDeadLetter() {
        List<OutboxEvent> events = outboxRepository.findFailedEventsForRetry(properties.getMaxRetries() + 1);
        for (OutboxEvent event : events) {
            if (event.getRetryCount() > properties.getMaxRetries()) {
                event.markAsFailed("Max retries exceeded");
                event.getStatus(); // trigger status update to DEAD_LETTER in entity
                outboxRepository.save(event);
                log.warn("Event {} moved to dead letter after {} retries", event.getId(), event.getRetryCount());
            }
        }
    }
}