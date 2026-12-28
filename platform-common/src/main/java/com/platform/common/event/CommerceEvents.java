package com.platform.common.event;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

public final class CommerceEvents {

    private CommerceEvents() {
    }

    public record OrderLineItem(UUID productId, int quantity, BigDecimal unitPrice) {
    }

    public record OrderCreatedEvent(
            UUID eventId,
            UUID orderId,
            UUID customerId,
            BigDecimal totalAmount,
            String currency,
            List<OrderLineItem> items,
            Instant occurredAt
    ) {
    }

    public record PaymentCompletedEvent(
            UUID eventId,
            UUID paymentId,
            UUID orderId,
            UUID customerId,
            BigDecimal amount,
            String currency,
            Instant occurredAt
    ) {
    }

    public record PaymentFailedEvent(
            UUID eventId,
            UUID orderId,
            UUID customerId,
            String reason,
            Instant occurredAt
    ) {
    }

    public record InventoryReleaseEvent(
            UUID eventId,
            UUID orderId,
            String reason,
            Instant occurredAt
    ) {
    }
}
