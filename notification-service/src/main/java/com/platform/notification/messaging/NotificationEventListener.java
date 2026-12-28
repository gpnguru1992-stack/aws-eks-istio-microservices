package com.platform.notification.messaging;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.platform.common.event.CommerceEvents.PaymentCompletedEvent;
import com.platform.common.event.CommerceEvents.PaymentFailedEvent;
import com.platform.common.event.KafkaTopics;
import com.platform.notification.service.NotificationService;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;

@Component
public class NotificationEventListener {

    private final NotificationService notificationService;
    private final ObjectMapper objectMapper;

    public NotificationEventListener(NotificationService notificationService, ObjectMapper objectMapper) {
        this.notificationService = notificationService;
        this.objectMapper = objectMapper;
    }

    @KafkaListener(topics = KafkaTopics.PAYMENT_COMPLETED, groupId = "notification-service")
    public void onPaymentCompleted(String payload) throws Exception {
        notificationService.recordOrderConfirmed(objectMapper.readValue(payload, PaymentCompletedEvent.class));
    }

    @KafkaListener(topics = KafkaTopics.PAYMENT_FAILED, groupId = "notification-service")
    public void onPaymentFailed(String payload) throws Exception {
        notificationService.recordOrderCancelled(objectMapper.readValue(payload, PaymentFailedEvent.class));
    }
}
