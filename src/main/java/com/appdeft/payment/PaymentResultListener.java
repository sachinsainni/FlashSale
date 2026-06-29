package com.appdeft.payment;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;

import com.appdeft.event.KafkaTopics;
import com.appdeft.event.PaymentResultEvent;

@Component
@ConditionalOnProperty(name = "app.kafka.enabled", havingValue = "true", matchIfMissing = true)
public class PaymentResultListener {
    private final PaymentResultService paymentResultService;

    public PaymentResultListener(PaymentResultService paymentResultService) {
        this.paymentResultService = paymentResultService;
    }

    @KafkaListener(topics = KafkaTopics.PAYMENT_SUCCESS, groupId = "order-payment-results")
    public void onSuccess(PaymentResultEvent event) {
        paymentResultService.applySuccess(event);
    }

    @KafkaListener(topics = KafkaTopics.PAYMENT_FAILED, groupId = "order-payment-results")
    public void onFailure(PaymentResultEvent event) {
        paymentResultService.applyFailure(event);
    }
}
