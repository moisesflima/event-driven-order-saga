package com.example.common.event;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import java.util.Objects;

/**
 * Payload for OrderConfirmed event.
 */
public record OrderConfirmedPayload(
    @NotBlank String eventType,
    @NotBlank String orderId,
    @NotBlank String customerId
) implements EventPayload {

    @JsonCreator
    public OrderConfirmedPayload {
        Objects.requireNonNull(eventType, "eventType cannot be null");
        Objects.requireNonNull(orderId, "orderId cannot be null");
        Objects.requireNonNull(customerId, "customerId cannot be null");
    }

    @Override
    public OrderItem getOrderItem() {
        return new OrderItem("N/A", 0);
    }
}