package com.appdeft.payment;

import jakarta.validation.Valid;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.appdeft.common.BusinessException;
import com.appdeft.idempotency.IdempotencyService;

@RestController
@RequestMapping("/api/payments")
public class PaymentController {
    private static final String SCOPE = "initiate-payment";

    private final PaymentService paymentService;
    private final IdempotencyService idempotencyService;

    public PaymentController(PaymentService paymentService, IdempotencyService idempotencyService) {
        this.paymentService = paymentService;
        this.idempotencyService = idempotencyService;
    }

    @PostMapping
    ResponseEntity<?> initiate(@RequestHeader(name = "Idempotency-Key", required = false) String idempotencyKey,
                               @Valid @RequestBody PaymentDtos.InitiatePaymentRequest request) {
        if (idempotencyKey == null || idempotencyKey.isBlank()) {
            throw new BusinessException(HttpStatus.BAD_REQUEST, "Idempotency-Key header is required");
        }
        var replay = idempotencyService.replayIfPresent(SCOPE, idempotencyKey, request);
        if (replay.isPresent()) {
            return jsonReplay(replay.get());
        }
        PaymentDtos.PaymentResponse response = paymentService.initiate(request);
        idempotencyService.save(SCOPE, idempotencyKey, request, response, 202);
        return ResponseEntity.status(HttpStatus.ACCEPTED).body(response);
    }

    @GetMapping("/{id}")
    PaymentDtos.PaymentResponse get(@PathVariable Long id) {
        return paymentService.get(id);
    }

    private ResponseEntity<String> jsonReplay(ResponseEntity<String> response) {
        return ResponseEntity.status(response.getStatusCode())
                .header(HttpHeaders.CONTENT_TYPE, MediaType.APPLICATION_JSON_VALUE)
                .body(response.getBody());
    }
}
