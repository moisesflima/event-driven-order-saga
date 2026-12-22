package com.example.common.event;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import java.util.Objects;

/**
 * Payload for ReleaseInventory compensation event.
 */
public record ReleaseInventoryPayload(
    @NotBlank String eventType,
    @NotBlank String orderId,
    @NotBlank String sku,
    @NotNull int quantityToRelease
) implements EventPayload {

    @JsonCreator
    public ReleaseInventoryPayload {
        Objects.requireNonNull(eventType, "eventType cannot be null");
        Objects.requireNonNull(orderId, "orderId cannot be null");
        Objects.requireNonNull(sku, "sku cannot be null");
        if (quantityToRelease <= 0) {
            throw new IllegalArgumentException("quantityToRelease must be positive");
        }
    }

    @Override
    public OrderItem getOrderItem() {
        return new OrderItem(sku, quantityToRelease);
    }
}