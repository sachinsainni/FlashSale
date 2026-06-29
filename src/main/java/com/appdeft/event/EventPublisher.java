package com.appdeft.event;

public interface EventPublisher {
    void publishPaymentRequested(PaymentRequestedEvent event);

    void publishPaymentSucceeded(PaymentResultEvent event);

    void publishPaymentFailed(PaymentResultEvent event);
}
