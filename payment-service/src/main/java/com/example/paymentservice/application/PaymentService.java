package com.example.paymentservice.application;

import com.example.common.event.DomainEvent;
import com.example.common.event.InventoryReservedEvent;
import com.example.common.event.PaymentApprovedEvent;
import com.example.common.event.PaymentRejectedEvent;
import com.example.common.outbox.OutboxPublisher;
import com.example.paymentservice.adapters.out.persistence.PaymentRepository;
import com.example.paymentservice.domain.Payment;
import com.example.paymentservice.domain.PaymentStatus;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.NoSuchElementException;
import java.util.UUID;

/**
 * Application service for payment processing.
 * Simulates payment approval/rejection based on customer ID.
 */
@Service
@Transactional
public class PaymentService {

    private static final Logger log = LoggerFactory.getLogger(PaymentService.class);

    // Demo: customer ID that always gets rejected
    private static final String DECLINED_CUSTOMER = "DECLINED";

    private final PaymentRepository paymentRepository;
    private final OutboxPublisher outboxPublisher;

    public PaymentService(PaymentRepository paymentRepository, OutboxPublisher outboxPublisher) {
        this.paymentRepository = paymentRepository;
        this.outboxPublisher = outboxPublisher;
    }

    /**
     * Handles InventoryReserved event - processes payment for the order.
     */
    public void handleInventoryReserved(InventoryReservedEvent event) {
        String orderId = event.getAggregateId();
        // In a real system, we'd fetch order details from order service
        // For demo, we'll create a payment with a fixed amount
        BigDecimal amount = new BigDecimal("99.99"); // Demo amount
        String customerId = "customer-" + orderId.substring(0, 8); // Demo customer ID

        // Check if payment already exists (idempotency)
        if (paymentRepository.findByOrderId(orderId).isPresent()) {
            log.debug("Payment already exists for order {}", orderId);
            return;
        }

        Payment payment = new Payment(orderId, customerId, amount, "USD");
        paymentRepository.save(payment);

        // Simulate payment processing
        if (DECLINED_CUSTOMER.equals(customerId)) {
            rejectPayment(payment, "Payment declined by issuer (demo customer)");
        } else {
            approvePayment(payment, "mock-gateway", "txn-" + UUID.randomUUID().toString().substring(0, 8));
        }
    }

    private void approvePayment(Payment payment, String paymentMethod, String externalTransactionId) {
        payment.approve(paymentMethod, externalTransactionId);
        paymentRepository.save(payment);

        // Publish PaymentApproved event
        var payload = new com.example.common.event.PaymentApprovedPayload(
            PaymentApprovedEvent.EVENT_TYPE,
            payment.getOrderId(),
            payment.getId().toString(),
            payment.getAmount(),
            payment.getCurrency()
        );

        PaymentApprovedEvent event = PaymentApprovedEvent.create(
            payment.getOrderId(),
            payment.getOrderId(),
            payload
        );

        outboxPublisher.publish(event);
        log.info("Payment {} approved for order {}", payment.getId(), payment.getOrderId());
    }

    private void rejectPayment(Payment payment, String reason) {
        payment.reject(reason);
        paymentRepository.save(payment);

        // Publish PaymentRejected event
        var payload = new com.example.common.event.PaymentRejectedPayload(
            PaymentRejectedEvent.EVENT_TYPE,
            payment.getOrderId(),
            payment.getId().toString(),
            payment.getAmount(),
            payment.getCurrency(),
            reason
        );

        PaymentRejectedEvent event = PaymentRejectedEvent.create(
            payment.getOrderId(),
            payment.getOrderId(),
            payload
        );

        outboxPublisher.publish(event);
        log.info("Payment {} rejected for order {}: {}", payment.getId(), payment.getOrderId(), reason);
    }

    @Transactional(readOnly = true)
    public Payment getPaymentByOrderId(String orderId) {
        return paymentRepository.findByOrderId(orderId)
            .orElseThrow(() -> new NoSuchElementException("Payment not found for order: " + orderId));
    }
}