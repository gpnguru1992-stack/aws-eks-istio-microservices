package com.platform.payment.messaging;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.platform.common.event.CommerceEvents.OrderCreatedEvent;
import com.platform.common.event.KafkaTopics;
import com.platform.payment.service.PaymentService;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;

@Component
public class PaymentOrderListener {

    private final PaymentService paymentService;
    private final ObjectMapper objectMapper;

    public PaymentOrderListener(PaymentService paymentService, ObjectMapper objectMapper) {
        this.paymentService = paymentService;
        this.objectMapper = objectMapper;
    }

    @KafkaListener(topics = KafkaTopics.ORDER_CREATED, groupId = "payment-service")
    public void onOrderCreated(String payload) throws Exception {
        OrderCreatedEvent event = objectMapper.readValue(payload, OrderCreatedEvent.class);
        paymentService.processOrderPayment(event);
    }
}
