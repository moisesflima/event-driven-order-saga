package com.example.common.event;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import java.util.Objects;

/**
 * Payload for InventoryRejected event.
 */
public record InventoryRejectedPayload(
    @NotBlank String eventType,
    @NotBlank String orderId,
    @NotBlank String sku,
    @NotNull int quantityRequested,
    @NotBlank String reason
) implements EventPayload {

    @JsonCreator
    public InventoryRejectedPayload {
        Objects.requireNonNull(eventType, "eventType cannot be null");
        Objects.requireNonNull(orderId, "orderId cannot be null");
        Objects.requireNonNull(sku, "sku cannot be null");
        Objects.requireNonNull(reason, "reason cannot be null");
        if (quantityRequested <= 0) {
            throw new IllegalArgumentException("quantityRequested must be positive");
        }
    }

    @Override
    public OrderItem getOrderItem() {
        return new OrderItem(sku, quantityRequested);
    }
}