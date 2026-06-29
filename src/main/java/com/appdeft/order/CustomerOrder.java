package com.appdeft.order;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import jakarta.persistence.Version;

import java.math.BigDecimal;
import java.time.Instant;

import com.appdeft.product.Product;

@Entity
@Table(name = "customer_orders", uniqueConstraints = @UniqueConstraint(name = "uk_order_user_product", columnNames = {"user_id", "product_id"}))
public class CustomerOrder {
    @Id
    private String id;

    @Column(name = "user_id", nullable = false)
    private Long userId;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "product_id", nullable = false)
    private Product product;

    @Column(nullable = false)
    private int quantity;

    @Column(nullable = false, precision = 19, scale = 2)
    private BigDecimal amount;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private OrderStatus status;

    @Column(nullable = false)
    private Instant expiresAt;

    @Column(nullable = false)
    private Instant createdAt = Instant.now();

    @Column(nullable = false)
    private Instant updatedAt = Instant.now();

    @Version
    private long version;

    protected CustomerOrder() {
    }

    public CustomerOrder(String id, Long userId, Product product, int quantity, BigDecimal amount, Instant expiresAt) {
        this.id = id;
        this.userId = userId;
        this.product = product;
        this.quantity = quantity;
        this.amount = amount;
        this.expiresAt = expiresAt;
        this.status = OrderStatus.PENDING;
    }

    public String getId() {
        return id;
    }

    public Long getUserId() {
        return userId;
    }

    public Product getProduct() {
        return product;
    }

    public int getQuantity() {
        return quantity;
    }

    public BigDecimal getAmount() {
        return amount;
    }

    public OrderStatus getStatus() {
        return status;
    }

    public Instant getExpiresAt() {
        return expiresAt;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }

    public boolean isTerminal() {
        return status == OrderStatus.CONFIRMED
                || status == OrderStatus.PAYMENT_FAILED
                || status == OrderStatus.EXPIRED
                || status == OrderStatus.FAILED
                || status == OrderStatus.REFUNDED;
    }

    public void markPaymentPending() {
        this.status = OrderStatus.PAYMENT_PENDING;
        touch();
    }

    public void markPaymentSuccess() {
        this.status = OrderStatus.PAYMENT_SUCCESS;
        touch();
    }

    public void confirm() {
        this.status = OrderStatus.CONFIRMED;
        touch();
    }

    public void markPaymentFailed() {
        this.status = OrderStatus.PAYMENT_FAILED;
        touch();
    }

    public void expire() {
        this.status = OrderStatus.EXPIRED;
        touch();
    }

    private void touch() {
        this.updatedAt = Instant.now();
    }
}
