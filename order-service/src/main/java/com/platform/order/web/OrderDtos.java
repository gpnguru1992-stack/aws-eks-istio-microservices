package com.platform.order.web;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

public final class OrderDtos {

    private OrderDtos() {
    }

    public record CreateOrderItem(@NotNull UUID productId, @Min(1) int quantity) {
    }

    public record CreateOrderRequest(@NotEmpty List<@Valid CreateOrderItem> items) {
    }

    public record OrderItemResponse(UUID productId, String productName, int quantity, BigDecimal unitPrice) {
    }

    public record OrderResponse(
            UUID id,
            UUID customerId,
            String status,
            BigDecimal totalAmount,
            String currency,
            String failureReason,
            Instant createdAt,
            List<OrderItemResponse> items
    ) {
    }
}
