package com.example.common.event;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import java.math.BigDecimal;
import java.util.Objects;

/**
 * Payload for PaymentApproved event.
 */
public record PaymentApprovedPayload(
    @NotBlank String eventType,
    @NotBlank String orderId,
    @NotBlank String paymentId,
    @NotNull BigDecimal amount,
    @NotBlank String currency
) implements EventPayload {

    @JsonCreator
    public PaymentApprovedPayload {
        Objects.requireNonNull(eventType, "eventType cannot be null");
        Objects.requireNonNull(orderId, "orderId cannot be null");
        Objects.requireNonNull(paymentId, "paymentId cannot be null");
        Objects.requireNonNull(amount, "amount cannot be null");
        Objects.requireNonNull(currency, "currency cannot be null");
        if (amount.compareTo(BigDecimal.ZERO) <= 0) {
            throw new IllegalArgumentException("amount must be positive");
        }
    }

    @Override
    public OrderItem getOrderItem() {
        return new OrderItem("N/A", 0);
    }
}