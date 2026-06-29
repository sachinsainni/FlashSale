package com.appdeft.order;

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
@RequestMapping("/api/orders")
public class OrderController {
    private static final String SCOPE = "create-order";

    private final OrderService orderService;
    private final IdempotencyService idempotencyService;

    public OrderController(OrderService orderService, IdempotencyService idempotencyService) {
        this.orderService = orderService;
        this.idempotencyService = idempotencyService;
    }

    @PostMapping
    ResponseEntity<?> create(@RequestHeader(name = "Idempotency-Key", required = false) String idempotencyKey,
                             @Valid @RequestBody OrderDtos.CreateOrderRequest request) {
        if (idempotencyKey == null || idempotencyKey.isBlank()) {
            throw new BusinessException(HttpStatus.BAD_REQUEST, "Idempotency-Key header is required");
        }
        var replay = idempotencyService.replayIfPresent(SCOPE, idempotencyKey, request);
        if (replay.isPresent()) {
            return jsonReplay(replay.get());
        }
        OrderDtos.OrderResponse response = orderService.create(request);
        idempotencyService.save(SCOPE, idempotencyKey, request, response, 201);
        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }

    @GetMapping("/{id}")
    OrderDtos.OrderResponse get(@PathVariable String id) {
        return orderService.get(id);
    }

    private ResponseEntity<String> jsonReplay(ResponseEntity<String> response) {
        return ResponseEntity.status(response.getStatusCode())
                .header(HttpHeaders.CONTENT_TYPE, MediaType.APPLICATION_JSON_VALUE)
                .body(response.getBody());
    }
}
