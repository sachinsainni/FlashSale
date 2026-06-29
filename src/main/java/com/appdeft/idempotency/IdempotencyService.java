package com.appdeft.idempotency;

import com.appdeft.common.BusinessException;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.Optional;

@Service
public class IdempotencyService {
    private final IdempotencyRepository repository;
    private final ObjectMapper objectMapper;

    public IdempotencyService(IdempotencyRepository repository, ObjectMapper objectMapper) {
        this.repository = repository;
        this.objectMapper = objectMapper;
    }

    @Transactional(readOnly = true)
    public Optional<ResponseEntity<String>> replayIfPresent(String scope, String key, Object payload) {
        return repository.findByScopeAndKey(scope, key).map(record -> {
            String hash = hash(payload);
            if (!record.getPayloadHash().equals(hash)) {
                throw new BusinessException(HttpStatus.CONFLICT, "Same idempotency key was already used with a different payload");
            }
            return ResponseEntity.status(record.getHttpStatus()).body(record.getResponseJson());
        });
    }

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void save(String scope, String key, Object payload, Object response, int httpStatus) {
        if (repository.findByScopeAndKey(scope, key).isPresent()) {
            return;
        }
        repository.save(new IdempotencyRecord(scope, key, hash(payload), json(response), httpStatus));
    }

    public String hash(Object payload) {
        try {
            byte[] json = objectMapper.writeValueAsBytes(payload);
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(json));
        } catch (JsonProcessingException | NoSuchAlgorithmException ex) {
            throw new IllegalStateException("Unable to hash idempotent payload", ex);
        }
    }

    private String json(Object value) {
        try {
            return objectMapper.writeValueAsString(value);
        } catch (JsonProcessingException ex) {
            throw new IllegalStateException("Unable to serialize idempotent response", ex);
        }
    }
}
