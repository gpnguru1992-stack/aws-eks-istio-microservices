package com.platform.notification.repository;

import com.platform.notification.domain.NotificationRecord;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface NotificationRepository extends JpaRepository<NotificationRecord, UUID> {
    boolean existsByEventId(UUID eventId);
    List<NotificationRecord> findByCustomerIdOrderByCreatedAtDesc(UUID customerId);
}
