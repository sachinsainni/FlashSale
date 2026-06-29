package com.appdeft.event;

public final class KafkaTopics {
    public static final String PAYMENT_REQUESTED = "payment.requested";
    public static final String PAYMENT_SUCCESS = "payment.success";
    public static final String PAYMENT_FAILED = "payment.failed";
    public static final String PAYMENT_DLT = "payment.dlt";

    private KafkaTopics() {
    }
}
