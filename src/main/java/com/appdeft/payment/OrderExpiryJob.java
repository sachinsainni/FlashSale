package com.appdeft.payment;

import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import com.appdeft.order.CustomerOrder;
import com.appdeft.order.OrderRepository;
import com.appdeft.product.ProductRepository;

import java.time.Instant;

@Component
public class OrderExpiryJob {
    private final OrderRepository orderRepository;
    private final ProductRepository productRepository;

    public OrderExpiryJob(OrderRepository orderRepository, ProductRepository productRepository) {
        this.orderRepository = orderRepository;
        this.productRepository = productRepository;
    }

    @Scheduled(fixedDelayString = "${app.order.expiry-scan-delay:15000}")
    @Transactional
    public void expireOverdueOrders() {
        for (CustomerOrder order : orderRepository.findExpirable(Instant.now())) {
            if (order.isTerminal()) {
                continue;
            }
            productRepository.releaseReservation(order.getProduct().getId(), order.getQuantity());
            order.expire();
        }
    }
}
