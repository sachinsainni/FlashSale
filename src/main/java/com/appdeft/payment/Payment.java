package com.appdeft.payment;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.OneToOne;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import jakarta.persistence.Version;

import java.math.BigDecimal;
import java.time.Instant;

import com.appdeft.order.CustomerOrder;

@Entity
@Table(name = "payments", uniqueConstraints = @UniqueConstraint(name = "uk_payment_order", columnNames = "order_id"))
public class Payment {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @OneToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "order_id", nullable = false)
    private CustomerOrder order;

    @Column(nullable = false, precision = 19, scale = 2)
    private BigDecimal amount;

    @Column(nullable = false)
    private String paymentMethod;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private PaymentStatus status;

    private String forceStatus;
    private String gatewayReference;

    @Column(nullable = false)
    private Instant createdAt = Instant.now();

    @Column(nullable = false)
    private Instant updatedAt = Instant.now();

    @Version
    private long version;

    protected Payment() {
    }

    public Payment(CustomerOrder order, BigDecimal amount, String paymentMethod, String forceStatus) {
        this.order = order;
        this.amount = amount;
        this.paymentMethod = paymentMethod;
        this.forceStatus = forceStatus;
        this.status = PaymentStatus.PENDING;
    }

    public Long getId() {
        return id;
    }

    public CustomerOrder getOrder() {
        return order;
    }

    public BigDecimal getAmount() {
        return amount;
    }

    public String getPaymentMethod() {
        return paymentMethod;
    }

    public PaymentStatus getStatus() {
        return status;
    }

    public String getForceStatus() {
        return forceStatus;
    }

    public String getGatewayReference() {
        return gatewayReference;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public void markSuccess(String gatewayReference) {
        if (status == PaymentStatus.SUCCESS) {
            return;
        }
        this.status = PaymentStatus.SUCCESS;
        this.gatewayReference = gatewayReference;
        touch();
    }

    public void markFailed(String gatewayReference) {
        if (status == PaymentStatus.FAILED) {
            return;
        }
        this.status = PaymentStatus.FAILED;
        this.gatewayReference = gatewayReference;
        touch();
    }

    private void touch() {
        this.updatedAt = Instant.now();
    }
}
