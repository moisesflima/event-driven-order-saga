package com.example.notificationconsumer.config;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;

/**
 * Configuration for notification consumer.
 */
@Configuration
@EnableScheduling
@ConditionalOnProperty(prefix = "notification", name = "enabled", havingValue = "true", matchIfMissing = true)
public class NotificationConsumerConfig {
    // No scheduled tasks needed for this consumer
}