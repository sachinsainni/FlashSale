package com.appdeft.payment;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import com.appdeft.event.EventPublisher;
import com.appdeft.event.KafkaTopics;
import com.appdeft.event.PaymentRequestedEvent;
import com.appdeft.event.PaymentResultEvent;
import com.appdeft.event.ProcessedEvent;
import com.appdeft.event.ProcessedEventRepository;

import java.time.Instant;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;

@Component
@ConditionalOnProperty(name = "app.kafka.enabled", havingValue = "true", matchIfMissing = true)
public class PaymentProcessor {
    private final PaymentRepository paymentRepository;
    private final ProcessedEventRepository processedEventRepository;
    private final EventPublisher eventPublisher;
    private final double successRate;

    public PaymentProcessor(PaymentRepository paymentRepository,
                            ProcessedEventRepository processedEventRepository,
                            EventPublisher eventPublisher,
                            @Value("${app.payment.success-rate}") double successRate) {
        this.paymentRepository = paymentRepository;
        this.processedEventRepository = processedEventRepository;
        this.eventPublisher = eventPublisher;
        this.successRate = successRate;
    }

    @KafkaListener(topics = KafkaTopics.PAYMENT_REQUESTED, groupId = "payment-processor")
    @Transactional
    public void process(PaymentRequestedEvent event) {
        if (!markProcessed(event.eventId(), "payment.requested")) {
            return;
        }
        Payment payment = paymentRepository.findByIdForUpdate(event.paymentId()).orElseThrow();
        String outcome = decideOutcome(event);
        String gatewayRef = "GW-" + UUID.randomUUID();
        PaymentResultEvent result = new PaymentResultEvent(
                UUID.randomUUID().toString(),
                event.eventId(),
                event.orderId(),
                event.paymentId(),
                outcome,
                gatewayRef,
                Instant.now()
        );
        if ("SUCCESS".equals(outcome)) {
            payment.markSuccess(gatewayRef);
            eventPublisher.publishPaymentSucceeded(result);
        } else {
            payment.markFailed(gatewayRef);
            eventPublisher.publishPaymentFailed(result);
        }
    }

    private boolean markProcessed(String eventId, String eventType) {
        try {
            processedEventRepository.saveAndFlush(new ProcessedEvent(eventId, eventType));
            return true;
        } catch (DataIntegrityViolationException duplicate) {
            return false;
        }
    }

    private String decideOutcome(PaymentRequestedEvent event) {
        if (event.forceStatus() != null && !event.forceStatus().isBlank()) {
            return event.forceStatus();
        }
        return ThreadLocalRandom.current().nextDouble() < successRate ? "SUCCESS" : "FAILED";
    }
}
