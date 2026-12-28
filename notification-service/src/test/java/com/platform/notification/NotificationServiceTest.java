package com.platform.notification;

import com.platform.common.event.CommerceEvents.PaymentCompletedEvent;
import com.platform.notification.service.NotificationService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.TestPropertySource;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest
@TestPropertySource(properties = {
        "spring.datasource.url=jdbc:h2:mem:notifdb;MODE=PostgreSQL;DB_CLOSE_DELAY=-1",
        "spring.datasource.username=sa",
        "spring.datasource.password=",
        "spring.jpa.hibernate.ddl-auto=create-drop",
        "spring.flyway.enabled=false",
        "spring.kafka.listener.auto-startup=false",
        "app.jwt.secret=test-secret-key-with-at-least-32-characters-length"
})
class NotificationServiceTest {

    @Autowired
    private NotificationService notificationService;

    @Test
    void deduplicatesNotificationsByEventId() {
        UUID customerId = UUID.randomUUID();
        PaymentCompletedEvent event = new PaymentCompletedEvent(
                UUID.randomUUID(), UUID.randomUUID(), UUID.randomUUID(),
                customerId, new BigDecimal("75.00"), "USD", Instant.now()
        );
        notificationService.recordOrderConfirmed(event);
        notificationService.recordOrderConfirmed(event);

        assertThat(notificationService.listForCustomer(customerId)).hasSize(1);
    }
}
