package com.platform.payment.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.platform.common.event.CommerceEvents.OrderCreatedEvent;
import com.platform.common.event.CommerceEvents.PaymentCompletedEvent;
import com.platform.common.event.CommerceEvents.PaymentFailedEvent;
import com.platform.common.event.KafkaTopics;
import com.platform.common.security.BearerTokenResolver.Principal;
import com.platform.common.web.ServiceException;
import com.platform.payment.domain.PaymentRecord;
import com.platform.payment.repository.PaymentRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;
import java.util.concurrent.TimeUnit;

@Service
public class PaymentService {

    private static final Logger log = LoggerFactory.getLogger(PaymentService.class);

    private final PaymentRepository paymentRepository;
    private final KafkaTemplate<String, String> kafkaTemplate;
    private final ObjectMapper objectMapper;
    private final BigDecimal maxAutoApproveAmount;

    public PaymentService(
            PaymentRepository paymentRepository,
            KafkaTemplate<String, String> kafkaTemplate,
            ObjectMapper objectMapper,
            @Value("${app.payments.max-auto-approve-amount:10000}") BigDecimal maxAutoApproveAmount
    ) {
        this.paymentRepository = paymentRepository;
        this.kafkaTemplate = kafkaTemplate;
        this.objectMapper = objectMapper;
        this.maxAutoApproveAmount = maxAutoApproveAmount;
    }

    @Transactional(rollbackFor = Exception.class)
    public void processOrderPayment(OrderCreatedEvent event) throws Exception {
        if (paymentRepository.existsByOrderId(event.orderId())) {
            log.info("Duplicate payment event ignored for order {}", event.orderId());
            return;
        }

        UUID paymentId = UUID.randomUUID();
        boolean approved = event.totalAmount().compareTo(maxAutoApproveAmount) <= 0;

        if (approved) {
            paymentRepository.save(new PaymentRecord(
                    paymentId, event.orderId(), event.customerId(),
                    event.totalAmount(), event.currency(), PaymentRecord.Status.COMPLETED, null
            ));
            PaymentCompletedEvent out = new PaymentCompletedEvent(
                    UUID.randomUUID(), paymentId, event.orderId(), event.customerId(),
                    event.totalAmount(), event.currency(), Instant.now()
            );
            kafkaTemplate.send(KafkaTopics.PAYMENT_COMPLETED, event.orderId().toString(), objectMapper.writeValueAsString(out))
                    .get(5, TimeUnit.SECONDS);
            log.info("Completed payment {} for order {}", paymentId, event.orderId());
        } else {
            String reason = "Order amount exceeds automated payment limit";
            paymentRepository.save(new PaymentRecord(
                    paymentId, event.orderId(), event.customerId(),
                    event.totalAmount(), event.currency(), PaymentRecord.Status.FAILED, reason
            ));
            PaymentFailedEvent out = new PaymentFailedEvent(
                    UUID.randomUUID(), event.orderId(), event.customerId(), reason, Instant.now()
            );
            kafkaTemplate.send(KafkaTopics.PAYMENT_FAILED, event.orderId().toString(), objectMapper.writeValueAsString(out))
                    .get(5, TimeUnit.SECONDS);
            log.warn("Declined payment for order {}: {}", event.orderId(), reason);
        }
    }

    @Transactional(readOnly = true)
    public PaymentRecord getByOrderId(UUID orderId, Principal principal) {
        PaymentRecord record = paymentRepository.findByOrderId(orderId)
                .orElseThrow(() -> ServiceException.notFound("Payment not found for order: " + orderId));
        if (!principal.isAdmin() && !record.getCustomerId().equals(principal.userId())) {
            throw ServiceException.forbidden("Not authorized to view this payment");
        }
        return record;
    }
}
