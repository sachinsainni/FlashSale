package com.appdeft.payment;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.appdeft.event.PaymentResultEvent;
import com.appdeft.event.ProcessedEvent;
import com.appdeft.event.ProcessedEventRepository;
import com.appdeft.order.CustomerOrder;
import com.appdeft.order.OrderRepository;
import com.appdeft.product.ProductRepository;

@Service
public class PaymentResultService {
    private final OrderRepository orderRepository;
    private final ProductRepository productRepository;
    private final ProcessedEventRepository processedEventRepository;
    private final PaymentRepository paymentRepository;

    public PaymentResultService(OrderRepository orderRepository,
                                ProductRepository productRepository,
                                ProcessedEventRepository processedEventRepository,
                                PaymentRepository paymentRepository) {
        this.orderRepository = orderRepository;
        this.productRepository = productRepository;
        this.processedEventRepository = processedEventRepository;
        this.paymentRepository = paymentRepository;
    }

    @Transactional
    public void applySuccess(PaymentResultEvent event) {
        if (!markProcessed(event.eventId(), "payment.success")) {
            return;
        }
        CustomerOrder order = orderRepository.findByIdForUpdate(event.orderId()).orElseThrow();
        if (order.isTerminal()) {
            return;
        }
        paymentRepository.findByIdForUpdate(event.paymentId())
                .ifPresent(payment -> payment.markSuccess(event.gatewayReference()));
        productRepository.commitReservation(order.getProduct().getId(), order.getQuantity());
        order.markPaymentSuccess();
        order.confirm();
    }

    @Transactional
    public void applyFailure(PaymentResultEvent event) {
        if (!markProcessed(event.eventId(), "payment.failed")) {
            return;
        }
        CustomerOrder order = orderRepository.findByIdForUpdate(event.orderId()).orElseThrow();
        if (order.isTerminal()) {
            return;
        }
        paymentRepository.findByIdForUpdate(event.paymentId())
                .ifPresent(payment -> payment.markFailed(event.gatewayReference()));
        productRepository.releaseReservation(order.getProduct().getId(), order.getQuantity());
        order.markPaymentFailed();
    }

    private boolean markProcessed(String eventId, String eventType) {
        try {
            processedEventRepository.saveAndFlush(new ProcessedEvent(eventId, eventType));
            return true;
        } catch (DataIntegrityViolationException duplicate) {
            return false;
        }
    }
}
