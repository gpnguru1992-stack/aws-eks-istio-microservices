package com.platform.payment.web;

import com.platform.common.security.BearerTokenResolver;
import com.platform.common.security.BearerTokenResolver.Principal;
import com.platform.common.security.JwtTokenProvider;
import com.platform.payment.domain.PaymentRecord;
import com.platform.payment.service.PaymentService;
import org.springframework.http.HttpHeaders;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/payments")
public class PaymentController {

    public record PaymentResponse(
            UUID id,
            UUID orderId,
            UUID customerId,
            BigDecimal amount,
            String currency,
            String status,
            String failureReason,
            Instant processedAt
    ) {
    }

    private final PaymentService paymentService;
    private final JwtTokenProvider jwtTokenProvider;

    public PaymentController(PaymentService paymentService, JwtTokenProvider jwtTokenProvider) {
        this.paymentService = paymentService;
        this.jwtTokenProvider = jwtTokenProvider;
    }

    @GetMapping("/order/{orderId}")
    public PaymentResponse getByOrderId(
            @RequestHeader(value = HttpHeaders.AUTHORIZATION, required = false) String authorization,
            @PathVariable UUID orderId
    ) {
        Principal principal = BearerTokenResolver.requirePrincipal(authorization, jwtTokenProvider);
        PaymentRecord r = paymentService.getByOrderId(orderId, principal);
        return new PaymentResponse(
                r.getId(), r.getOrderId(), r.getCustomerId(),
                r.getAmount(), r.getCurrency(), r.getStatus().name(),
                r.getFailureReason(), r.getProcessedAt()
        );
    }
}
