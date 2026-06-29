package com.appdeft.event;

import java.math.BigDecimal;
import java.time.Instant;

public record PaymentRequestedEvent(
        String eventId,
        String orderId,
        Long paymentId,
        BigDecimal amount,
        String paymentMethod,
        String forceStatus,
        Instant occurredAt
) {
}
