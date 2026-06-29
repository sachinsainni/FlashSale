package com.appdeft.payment;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.appdeft.common.BusinessException;
import com.appdeft.event.EventPublisher;
import com.appdeft.event.PaymentRequestedEvent;
import com.appdeft.order.CustomerOrder;
import com.appdeft.order.OrderRepository;
import com.appdeft.order.OrderStatus;

import java.time.Instant;
import java.util.Locale;
import java.util.UUID;

@Service
public class PaymentService {
    private final PaymentRepository paymentRepository;
    private final OrderRepository orderRepository;
    private final EventPublisher eventPublisher;

    public PaymentService(PaymentRepository paymentRepository, OrderRepository orderRepository, EventPublisher eventPublisher) {
        this.paymentRepository = paymentRepository;
        this.orderRepository = orderRepository;
        this.eventPublisher = eventPublisher;
    }

    @Transactional
    public PaymentDtos.PaymentResponse initiate(PaymentDtos.InitiatePaymentRequest request) {
        return paymentRepository.findByOrderId(request.orderId())
                .map(PaymentDtos.PaymentResponse::from)
                .orElseGet(() -> createPayment(request));
    }

    private PaymentDtos.PaymentResponse createPayment(PaymentDtos.InitiatePaymentRequest request) {
        CustomerOrder order = orderRepository.findByIdForUpdate(request.orderId())
                .orElseThrow(() -> new BusinessException(HttpStatus.NOT_FOUND, "Order not found"));
        if (order.getStatus() != OrderStatus.PENDING) {
            throw new BusinessException(HttpStatus.CONFLICT, "Only pending orders can be paid");
        }
        if (Instant.now().isAfter(order.getExpiresAt())) {
            throw new BusinessException(HttpStatus.CONFLICT, "Order payment window has expired");
        }
        if (order.getAmount().compareTo(request.amount()) != 0) {
            throw new BusinessException(HttpStatus.BAD_REQUEST, "Payment amount must match order amount");
        }
        String forced = normalizeForcedStatus(request.forceStatus());
        Payment payment = paymentRepository.save(new Payment(order, request.amount(), request.paymentMethod(), forced));
        order.markPaymentPending();
        eventPublisher.publishPaymentRequested(new PaymentRequestedEvent(
                UUID.randomUUID().toString(),
                order.getId(),
                payment.getId(),
                payment.getAmount(),
                payment.getPaymentMethod(),
                forced,
                Instant.now()
        ));
        return PaymentDtos.PaymentResponse.from(payment);
    }

    @Transactional(readOnly = true)
    public PaymentDtos.PaymentResponse get(Long id) {
        return PaymentDtos.PaymentResponse.from(paymentRepository.findById(id)
                .orElseThrow(() -> new BusinessException(HttpStatus.NOT_FOUND, "Payment not found")));
    }

    private String normalizeForcedStatus(String forceStatus) {
        if (forceStatus == null || forceStatus.isBlank()) {
            return null;
        }
        String normalized = forceStatus.trim().toUpperCase(Locale.ROOT);
        if (!normalized.equals("SUCCESS") && !normalized.equals("FAILED")) {
            throw new BusinessException(HttpStatus.BAD_REQUEST, "forceStatus must be SUCCESS or FAILED");
        }
        return normalized;
    }
}
