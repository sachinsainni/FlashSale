package com.appdeft.order;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

import java.math.BigDecimal;
import java.time.Instant;

public final class OrderDtos {
    private OrderDtos() {
    }

    public record CreateOrderRequest(
            @NotNull Long userId,
            @NotNull Long productId,
            @Min(1) int quantity
    ) {
    }

    public record OrderResponse(
            String orderId,
            Long userId,
            Long productId,
            int quantity,
            BigDecimal amount,
            OrderStatus status,
            Instant expiresAt,
            Instant createdAt
    ) {
        public static OrderResponse from(CustomerOrder order) {
            return new OrderResponse(
                    order.getId(),
                    order.getUserId(),
                    order.getProduct().getId(),
                    order.getQuantity(),
                    order.getAmount(),
                    order.getStatus(),
                    order.getExpiresAt(),
                    order.getCreatedAt()
            );
        }
    }
}
