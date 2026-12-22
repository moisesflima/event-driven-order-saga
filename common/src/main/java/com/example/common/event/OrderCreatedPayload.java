package com.example.common.event;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.util.List;
import java.util.Objects;

/**
 * Payload for OrderCreated event.
 */
public record OrderCreatedPayload(
    @NotBlank String eventType,
    @NotBlank String customerId,
    @NotNull @Valid @Size(min = 1) List<OrderItem> items
) implements EventPayload {

    @JsonCreator
    public OrderCreatedPayload {
        Objects.requireNonNull(eventType, "eventType cannot be null");
        Objects.requireNonNull(customerId, "customerId cannot be null");
        Objects.requireNonNull(items, "items cannot be null");
        if (items.isEmpty()) {
            throw new IllegalArgumentException("items must not be empty");
        }
    }

    @Override
    public OrderItem getOrderItem() {
        return items.get(0);
    }

    public record OrderItem(
        @NotBlank String sku,
        @NotNull int quantity
    ) {
        public OrderItem {
            Objects.requireNonNull(sku, "sku cannot be null");
            if (quantity <= 0) {
                throw new IllegalArgumentException("quantity must be positive");
            }
        }
    }
}