package com.appdeft.event;

import java.time.Instant;

public record PaymentResultEvent(
        String eventId,
        String sourceEventId,
        String orderId,
        Long paymentId,
        String status,
        String gatewayReference,
        Instant occurredAt
) {
}
