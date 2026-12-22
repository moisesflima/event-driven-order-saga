package com.example.orderservice.config;

import com.example.common.outbox.OutboxPublisher;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.scheduling.annotation.Scheduled;

/**
 * Configuration for order service including scheduled outbox publishing.
 */
@Configuration
@EnableScheduling
@ConditionalOnProperty(prefix = "outbox.publisher", name = "enabled", havingValue = "true", matchIfMissing = true)
public class OrderServiceConfig {

    private final OutboxPublisher outboxPublisher;

    public OrderServiceConfig(OutboxPublisher outboxPublisher) {
        this.outboxPublisher = outboxPublisher;
    }

    /**
     * Periodically publishes pending outbox events.
     */
    @Scheduled(fixedDelayString = "${outbox.publisher.poll-interval-ms:1000}")
    public void publishPendingEvents() {
        try {
            outboxPublisher.publishPendingEvents();
        } catch (Exception e) {
            // Log but don't throw - scheduler will retry next interval
            org.slf4j.LoggerFactory.getLogger(OrderServiceConfig.class)
                .error("Error publishing outbox events: {}", e.getMessage(), e);
        }
    }

    /**
     * Periodically retries failed outbox events.
     */
    @Scheduled(fixedDelay = 30000) // Every 30 seconds
    public void retryFailedEvents() {
        try {
            outboxPublisher.retryFailedEvents();
        } catch (Exception e) {
            org.slf4j.LoggerFactory.getLogger(OrderServiceConfig.class)
                .error("Error retrying failed outbox events: {}", e.getMessage(), e);
        }
    }

    /**
     * Periodically moves repeatedly failed events to dead letter.
     */
    @Scheduled(fixedDelay = 60000) // Every minute
    public void moveToDeadLetter() {
        try {
            outboxPublisher.moveToDeadLetter();
        } catch (Exception e) {
            org.slf4j.LoggerFactory.getLogger(OrderServiceConfig.class)
                .error("Error moving events to dead letter: {}", e.getMessage(), e);
        }
    }
}