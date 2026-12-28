package com.platform.order.messaging;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.platform.common.event.CommerceEvents.PaymentCompletedEvent;
import com.platform.common.event.CommerceEvents.PaymentFailedEvent;
import com.platform.common.event.KafkaTopics;
import com.platform.order.service.OrderService;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;

@Component
public class OrderSagaListener {

    private final OrderService orderService;
    private final ObjectMapper objectMapper;

    public OrderSagaListener(OrderService orderService, ObjectMapper objectMapper) {
        this.orderService = orderService;
        this.objectMapper = objectMapper;
    }

    @KafkaListener(topics = KafkaTopics.PAYMENT_COMPLETED, groupId = "order-service")
    public void onPaymentCompleted(String payload) throws Exception {
        PaymentCompletedEvent event = objectMapper.readValue(payload, PaymentCompletedEvent.class);
        orderService.confirmOrder(event.orderId());
    }

    @KafkaListener(topics = KafkaTopics.PAYMENT_FAILED, groupId = "order-service")
    public void onPaymentFailed(String payload) throws Exception {
        PaymentFailedEvent event = objectMapper.readValue(payload, PaymentFailedEvent.class);
        orderService.cancelOrderAndScheduleRelease(event.orderId(), event.reason());
    }
}
