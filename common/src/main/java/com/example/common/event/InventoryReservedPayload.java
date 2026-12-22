package com.example.common.event;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import java.util.Objects;

/**
 * Payload for InventoryReserved event.
 */
public record InventoryReservedPayload(
    @NotBlank String eventType,
    @NotBlank String orderId,
    @NotBlank String sku,
    @NotNull int quantityReserved
) implements EventPayload {

    @JsonCreator
    public InventoryReservedPayload {
        Objects.requireNonNull(eventType, "eventType cannot be null");
        Objects.requireNonNull(orderId, "orderId cannot be null");
        Objects.requireNonNull(sku, "sku cannot be null");
        if (quantityReserved <= 0) {
            throw new IllegalArgumentException("quantityReserved must be positive");
        }
    }

    @Override
    public OrderItem getOrderItem() {
        return new OrderItem(sku, quantityReserved);
    }
}