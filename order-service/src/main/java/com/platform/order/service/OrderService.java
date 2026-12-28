package com.platform.order.service;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.platform.common.event.CommerceEvents.InventoryReleaseEvent;
import com.platform.common.event.CommerceEvents.OrderCreatedEvent;
import com.platform.common.event.CommerceEvents.OrderLineItem;
import com.platform.common.event.KafkaTopics;
import com.platform.common.security.BearerTokenResolver.Principal;
import com.platform.common.web.ServiceException;
import com.platform.order.client.DownstreamClients;
import com.platform.order.client.DownstreamClients.ProductSummary;
import com.platform.order.client.DownstreamClients.ReserveLine;
import com.platform.order.client.DownstreamClients.ReserveRequest;
import com.platform.order.domain.CustomerOrder;
import com.platform.order.domain.OutboxEvent;
import com.platform.order.repository.OrderRepository;
import com.platform.order.repository.OutboxEventRepository;
import com.platform.order.web.OrderDtos.CreateOrderItem;
import com.platform.order.web.OrderDtos.CreateOrderRequest;
import com.platform.order.web.OrderDtos.OrderItemResponse;
import com.platform.order.web.OrderDtos.OrderResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

@Service
public class OrderService {

    private static final Logger log = LoggerFactory.getLogger(OrderService.class);

    private final OrderRepository orderRepository;
    private final OutboxEventRepository outboxRepository;
    private final DownstreamClients clients;
    private final ObjectMapper objectMapper;

    public OrderService(
            OrderRepository orderRepository,
            OutboxEventRepository outboxRepository,
            DownstreamClients clients,
            ObjectMapper objectMapper
    ) {
        this.orderRepository = orderRepository;
        this.outboxRepository = outboxRepository;
        this.clients = clients;
        this.objectMapper = objectMapper;
    }

    @Transactional
    public OrderResponse createOrder(UUID customerId, String idempotencyKey, CreateOrderRequest request) {
        if (idempotencyKey == null || idempotencyKey.isBlank() || idempotencyKey.length() > 128) {
            throw ServiceException.badRequest("Idempotency-Key header is required (1-128 chars)");
        }
        var existing = orderRepository.findByCustomerIdAndIdempotencyKey(customerId, idempotencyKey);
        if (existing.isPresent()) {
            return toResponse(existing.get());
        }

        UUID orderId = UUID.randomUUID();
        String currency = null;
        BigDecimal total = BigDecimal.ZERO;
        List<ReserveLine> reserveLines = new ArrayList<>();
        List<OrderLineItem> eventLines = new ArrayList<>();
        List<ProductSummary> products = new ArrayList<>();

        for (CreateOrderItem item : request.items()) {
            ProductSummary product = clients.getProduct(item.productId());
            if (product == null || !product.active()) {
                throw ServiceException.notFound("Product not available: " + item.productId());
            }
            if (currency == null) {
                currency = product.currency();
            } else if (!currency.equalsIgnoreCase(product.currency())) {
                throw ServiceException.badRequest("Mixed-currency orders are not supported");
            }
            BigDecimal lineTotal = product.price().multiply(BigDecimal.valueOf(item.quantity()));
            total = total.add(lineTotal);
            products.add(product);
            reserveLines.add(new ReserveLine(product.id(), item.quantity()));
            eventLines.add(new OrderLineItem(product.id(), item.quantity(), product.price()));
        }

        try {
            clients.reserveInventory(new ReserveRequest(orderId, reserveLines));

            CustomerOrder order = new CustomerOrder(orderId, customerId, idempotencyKey, total, currency);
            for (int i = 0; i < request.items().size(); i++) {
                CreateOrderItem reqItem = request.items().get(i);
                ProductSummary prod = products.get(i);
                order.addItem(prod.id(), prod.name(), reqItem.quantity(), prod.price());
            }
            orderRepository.save(order);

            OrderCreatedEvent event = new OrderCreatedEvent(
                    UUID.randomUUID(), orderId, customerId, total, currency, eventLines, Instant.now()
            );
            outboxRepository.save(new OutboxEvent(
                    UUID.randomUUID(), orderId, KafkaTopics.ORDER_CREATED, toJson(event)
            ));
            orderRepository.flush();
            outboxRepository.flush();
            log.info("Created order {} for customer {}", orderId, customerId);
            return toResponse(order);
        } catch (RuntimeException ex) {
            try {
                clients.releaseInventory(orderId);
            } catch (Exception compEx) {
                log.error("Failed compensating inventory release for order {}", orderId, compEx);
            }
            throw ex;
        }
    }

    @Transactional(readOnly = true)
    public OrderResponse getById(UUID orderId, Principal principal) {
        CustomerOrder order = orderRepository.findById(orderId)
                .orElseThrow(() -> ServiceException.notFound("Order not found: " + orderId));
        if (!principal.isAdmin() && !order.getCustomerId().equals(principal.userId())) {
            throw ServiceException.forbidden("Not authorized to view this order");
        }
        return toResponse(order);
    }

    @Transactional(readOnly = true)
    public List<OrderResponse> listForCustomer(UUID customerId) {
        return orderRepository.findByCustomerIdOrderByCreatedAtDesc(customerId).stream()
                .map(OrderService::toResponse)
                .toList();
    }

    @Transactional
    public void confirmOrder(UUID orderId) {
        orderRepository.findById(orderId).ifPresent(order -> {
            if (order.getStatus() == CustomerOrder.Status.PENDING_PAYMENT) {
                order.confirm();
                orderRepository.save(order);
                log.info("Confirmed order {}", orderId);
            }
        });
    }

    @Transactional
    public void cancelOrderAndScheduleRelease(UUID orderId, String reason) {
        orderRepository.findById(orderId).ifPresent(order -> {
            if (order.getStatus() == CustomerOrder.Status.PENDING_PAYMENT) {
                order.cancel(reason);
                orderRepository.save(order);
                InventoryReleaseEvent releaseEvent = new InventoryReleaseEvent(
                        UUID.randomUUID(), orderId, reason, Instant.now()
                );
                outboxRepository.save(new OutboxEvent(
                        UUID.randomUUID(), orderId, KafkaTopics.INVENTORY_RELEASE, toJson(releaseEvent)
                ));
                log.info("Cancelled order {} and queued inventory release", orderId);
            }
        });
    }

    private String toJson(Object value) {
        try {
            return objectMapper.writeValueAsString(value);
        } catch (JsonProcessingException ex) {
            throw new IllegalStateException("Failed to serialize event", ex);
        }
    }

    private static OrderResponse toResponse(CustomerOrder o) {
        List<OrderItemResponse> itemResponses = o.getItems().stream()
                .map(i -> new OrderItemResponse(i.getProductId(), i.getProductName(), i.getQuantity(), i.getUnitPrice()))
                .toList();
        return new OrderResponse(
                o.getId(), o.getCustomerId(), o.getStatus().name(),
                o.getTotalAmount(), o.getCurrency(), o.getFailureReason(),
                o.getCreatedAt(), itemResponses
        );
    }
}
