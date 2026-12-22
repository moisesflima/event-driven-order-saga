package com.example.common.event;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import java.math.BigDecimal;
import java.util.Objects;

/**
 * Payload for PaymentRejected event.
 */
public record PaymentRejectedPayload(
    @NotBlank String eventType,
    @NotBlank String orderId,
    @NotBlank String paymentId,
    @NotNull BigDecimal amount,
    @NotBlank String currency,
    @NotBlank String reason
) implements EventPayload {

    @JsonCreator
    public PaymentRejectedPayload {
        Objects.requireNonNull(eventType, "eventType cannot be null");
        Objects.requireNonNull(orderId, "orderId cannot be null");
        Objects.requireNonNull(paymentId, "paymentId cannot be null");
        Objects.requireNonNull(amount, "amount cannot be null");
        Objects.requireNonNull(currency, "currency cannot be null");
        Objects.requireNonNull(reason, "reason cannot be null");
        if (amount.compareTo(BigDecimal.ZERO) <= 0) {
            throw new IllegalArgumentException("amount must be positive");
        }
    }

    @Override
    public OrderItem getOrderItem() {
        return new OrderItem("N/A", 0);
    }
}