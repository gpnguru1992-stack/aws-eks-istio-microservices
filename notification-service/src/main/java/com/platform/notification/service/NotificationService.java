package com.platform.notification.service;

import com.platform.common.event.CommerceEvents.PaymentCompletedEvent;
import com.platform.common.event.CommerceEvents.PaymentFailedEvent;
import com.platform.notification.domain.NotificationRecord;
import com.platform.notification.repository.NotificationRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.UUID;

@Service
public class NotificationService {

    private static final Logger log = LoggerFactory.getLogger(NotificationService.class);

    private final NotificationRepository repository;

    public NotificationService(NotificationRepository repository) {
        this.repository = repository;
    }

    @Transactional
    public void recordOrderConfirmed(PaymentCompletedEvent event) {
        if (repository.existsByEventId(event.eventId())) {
            return;
        }
        String msg = "Order " + event.orderId() + " confirmed. Payment of " + event.amount() + " " + event.currency() + " succeeded.";
        repository.save(new NotificationRecord(
                UUID.randomUUID(), event.eventId(), event.customerId(), event.orderId(), "EMAIL", msg
        ));
        log.info("Recorded confirmation notification for order {}", event.orderId());
    }

    @Transactional
    public void recordOrderCancelled(PaymentFailedEvent event) {
        if (repository.existsByEventId(event.eventId())) {
            return;
        }
        String msg = "Order " + event.orderId() + " cancelled: " + event.reason();
        repository.save(new NotificationRecord(
                UUID.randomUUID(), event.eventId(), event.customerId(), event.orderId(), "EMAIL", msg
        ));
        log.info("Recorded cancellation notification for order {}", event.orderId());
    }

    @Transactional(readOnly = true)
    public List<NotificationRecord> listForCustomer(UUID customerId) {
        return repository.findByCustomerIdOrderByCreatedAtDesc(customerId);
    }
}
