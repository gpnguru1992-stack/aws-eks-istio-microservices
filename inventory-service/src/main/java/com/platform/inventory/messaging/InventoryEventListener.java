package com.platform.inventory.messaging;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.platform.common.event.CommerceEvents.InventoryReleaseEvent;
import com.platform.common.event.CommerceEvents.PaymentCompletedEvent;
import com.platform.common.event.KafkaTopics;
import com.platform.inventory.service.InventoryService;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;

@Component
public class InventoryEventListener {

    private final InventoryService inventoryService;
    private final ObjectMapper objectMapper;

    public InventoryEventListener(InventoryService inventoryService, ObjectMapper objectMapper) {
        this.inventoryService = inventoryService;
        this.objectMapper = objectMapper;
    }

    @KafkaListener(topics = KafkaTopics.PAYMENT_COMPLETED, groupId = "inventory-service")
    public void onPaymentCompleted(String payload) throws Exception {
        PaymentCompletedEvent event = objectMapper.readValue(payload, PaymentCompletedEvent.class);
        inventoryService.commit(event.orderId());
    }

    @KafkaListener(topics = KafkaTopics.INVENTORY_RELEASE, groupId = "inventory-service")
    public void onInventoryRelease(String payload) throws Exception {
        InventoryReleaseEvent event = objectMapper.readValue(payload, InventoryReleaseEvent.class);
        inventoryService.release(event.orderId());
    }
}
