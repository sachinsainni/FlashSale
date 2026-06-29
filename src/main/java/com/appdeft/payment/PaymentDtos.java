package com.appdeft.payment;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

import java.math.BigDecimal;
import java.time.Instant;

public final class PaymentDtos {
    private PaymentDtos() {
    }

    public record InitiatePaymentRequest(
            @NotBlank String orderId,
            @NotNull @DecimalMin("0.01") BigDecimal amount,
            @NotBlank String paymentMethod,
            String forceStatus
    ) {
    }

    public record PaymentResponse(
            Long paymentId,
            String orderId,
            BigDecimal amount,
            String paymentMethod,
            PaymentStatus status,
            String gatewayReference,
            Instant createdAt
    ) {
        public static PaymentResponse from(Payment payment) {
            return new PaymentResponse(
                    payment.getId(),
                    payment.getOrder().getId(),
                    payment.getAmount(),
                    payment.getPaymentMethod(),
                    payment.getStatus(),
                    payment.getGatewayReference(),
                    payment.getCreatedAt()
            );
        }
    }
}
