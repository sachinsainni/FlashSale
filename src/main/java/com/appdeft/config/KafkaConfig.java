package com.appdeft.config;

import org.apache.kafka.clients.admin.NewTopic;
import org.apache.kafka.common.TopicPartition;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.kafka.config.TopicBuilder;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.listener.CommonErrorHandler;
import org.springframework.kafka.listener.DeadLetterPublishingRecoverer;
import org.springframework.kafka.listener.DefaultErrorHandler;
import org.springframework.util.backoff.FixedBackOff;

import com.appdeft.event.EventPublisher;
import com.appdeft.event.KafkaTopics;
import com.appdeft.event.PaymentRequestedEvent;
import com.appdeft.event.PaymentResultEvent;

@Configuration
public class KafkaConfig {
    @Bean
    @ConditionalOnProperty(name = "app.kafka.enabled", havingValue = "true", matchIfMissing = true)
    NewTopic paymentRequestedTopic() {
        return TopicBuilder.name(KafkaTopics.PAYMENT_REQUESTED).partitions(3).replicas(1).build();
    }

    @Bean
    @ConditionalOnProperty(name = "app.kafka.enabled", havingValue = "true", matchIfMissing = true)
    NewTopic paymentSuccessTopic() {
        return TopicBuilder.name(KafkaTopics.PAYMENT_SUCCESS).partitions(3).replicas(1).build();
    }

    @Bean
    @ConditionalOnProperty(name = "app.kafka.enabled", havingValue = "true", matchIfMissing = true)
    NewTopic paymentFailedTopic() {
        return TopicBuilder.name(KafkaTopics.PAYMENT_FAILED).partitions(3).replicas(1).build();
    }

    @Bean
    @ConditionalOnProperty(name = "app.kafka.enabled", havingValue = "true", matchIfMissing = true)
    NewTopic paymentDltTopic() {
        return TopicBuilder.name(KafkaTopics.PAYMENT_DLT).partitions(3).replicas(1).build();
    }

    @Bean
    @ConditionalOnProperty(name = "app.kafka.enabled", havingValue = "true", matchIfMissing = true)
    EventPublisher kafkaEventPublisher(KafkaTemplate<String, Object> kafkaTemplate) {
        return new EventPublisher() {
            @Override
            public void publishPaymentRequested(PaymentRequestedEvent event) {
                kafkaTemplate.send(KafkaTopics.PAYMENT_REQUESTED, event.orderId(), event);
            }

            @Override
            public void publishPaymentSucceeded(PaymentResultEvent event) {
                kafkaTemplate.send(KafkaTopics.PAYMENT_SUCCESS, event.orderId(), event);
            }

            @Override
            public void publishPaymentFailed(PaymentResultEvent event) {
                kafkaTemplate.send(KafkaTopics.PAYMENT_FAILED, event.orderId(), event);
            }
        };
    }

    @Bean
    @ConditionalOnProperty(name = "app.kafka.enabled", havingValue = "true", matchIfMissing = true)
    CommonErrorHandler kafkaErrorHandler(KafkaTemplate<String, Object> kafkaTemplate) {
        DeadLetterPublishingRecoverer recoverer = new DeadLetterPublishingRecoverer(
                kafkaTemplate,
                (record, exception) -> new TopicPartition(KafkaTopics.PAYMENT_DLT, record.partition())
        );
        return new DefaultErrorHandler(recoverer, new FixedBackOff(1000L, 3L));
    }

    @Bean
    @ConditionalOnProperty(name = "app.kafka.enabled", havingValue = "false")
    EventPublisher noOpEventPublisher() {
        return new EventPublisher() {
            @Override
            public void publishPaymentRequested(PaymentRequestedEvent event) {
            }

            @Override
            public void publishPaymentSucceeded(PaymentResultEvent event) {
            }

            @Override
            public void publishPaymentFailed(PaymentResultEvent event) {
            }
        };
    }
}
