package com.appdeft.idempotency;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;

import java.time.Instant;

@Entity
@Table(name = "idempotency_records", uniqueConstraints = @UniqueConstraint(name = "uk_idempotency_scope_key", columnNames = {"scope", "idempotency_key"}))
public class IdempotencyRecord {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private String scope;

    @Column(name = "idempotency_key", nullable = false)
    private String key;

    @Column(nullable = false, length = 128)
    private String payloadHash;

    @Column(nullable = false, columnDefinition = "text")
    private String responseJson;

    @Column(nullable = false)
    private int httpStatus;

    @Column(nullable = false)
    private Instant createdAt = Instant.now();

    protected IdempotencyRecord() {
    }

    public IdempotencyRecord(String scope, String key, String payloadHash, String responseJson, int httpStatus) {
        this.scope = scope;
        this.key = key;
        this.payloadHash = payloadHash;
        this.responseJson = responseJson;
        this.httpStatus = httpStatus;
    }

    public String getPayloadHash() {
        return payloadHash;
    }

    public String getResponseJson() {
        return responseJson;
    }

    public int getHttpStatus() {
        return httpStatus;
    }
}
