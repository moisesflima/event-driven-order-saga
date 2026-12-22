package com.example.common.event;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import java.util.Objects;

/**
 * Payload for OrderCancelled event.
 */
public record OrderCancelledPayload(
    @NotBlank String eventType,
    @NotBlank String orderId,
    @NotBlank String customerId,
    @NotBlank String reason
) implements EventPayload {

    @JsonCreator
    public OrderCancelledPayload {
        Objects.requireNonNull(eventType, "eventType cannot be null");
        Objects.requireNonNull(orderId, "orderId cannot be null");
        Objects.requireNonNull(customerId, "customerId cannot be null");
        Objects.requireNonNull(reason, "reason cannot be null");
    }

    @Override
    public OrderItem getOrderItem() {
        return new OrderItem("N/A", 0);
    }
}