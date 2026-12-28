package com.platform.common.event;

public final class KafkaTopics {
    public static final String ORDER_CREATED = "commerce.order.created";
    public static final String PAYMENT_COMPLETED = "commerce.payment.completed";
    public static final String PAYMENT_FAILED = "commerce.payment.failed";
    public static final String INVENTORY_RELEASE = "commerce.inventory.release";

    private KafkaTopics() {
    }
}
