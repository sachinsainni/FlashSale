package com.appdeft.order;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.appdeft.common.BusinessException;
import com.appdeft.product.Product;
import com.appdeft.product.ProductRepository;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDateTime;
import java.util.UUID;

@Service
public class OrderService {
    private final OrderRepository orderRepository;
    private final ProductRepository productRepository;
    private final Duration paymentTimeout;

    public OrderService(OrderRepository orderRepository,
                        ProductRepository productRepository,
                        @Value("${app.order.payment-timeout}") Duration paymentTimeout) {
        this.orderRepository = orderRepository;
        this.productRepository = productRepository;
        this.paymentTimeout = paymentTimeout;
    }

    @Transactional
    public OrderDtos.OrderResponse create(OrderDtos.CreateOrderRequest request) {
        Product product = productRepository.findById(request.productId())
                .orElseThrow(() -> new BusinessException(HttpStatus.NOT_FOUND, "Product not found"));

        if (orderRepository.existsByUserIdAndProductId(request.userId(), request.productId())) {
            throw new BusinessException(HttpStatus.CONFLICT, "User has already purchased this product");
        }

        int reserved = productRepository.reserveStock(request.productId(), request.quantity(), LocalDateTime.now());
        if (reserved == 0) {
            throw new BusinessException(HttpStatus.CONFLICT, "Sale is inactive or insufficient stock is available");
        }

        try {
            BigDecimal amount = product.getPrice().multiply(BigDecimal.valueOf(request.quantity()));
            CustomerOrder order = new CustomerOrder(
                    "ORD-" + UUID.randomUUID(),
                    request.userId(),
                    product,
                    request.quantity(),
                    amount,
                    Instant.now().plus(paymentTimeout)
            );
            return OrderDtos.OrderResponse.from(orderRepository.saveAndFlush(order));
        } catch (DataIntegrityViolationException ex) {
            productRepository.releaseReservation(request.productId(), request.quantity());
            throw new BusinessException(HttpStatus.CONFLICT, "User has already purchased this product");
        }
    }

    @Transactional(readOnly = true)
    public OrderDtos.OrderResponse get(String id) {
        return OrderDtos.OrderResponse.from(orderRepository.findById(id)
                .orElseThrow(() -> new BusinessException(HttpStatus.NOT_FOUND, "Order not found")));
    }
}
