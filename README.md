# Flash Sale & Payment Processing Platform

Production-oriented Spring Boot backend for flash-sale inventory reservation and asynchronous payment processing.

## Tech Stack

- Java 17, Spring Boot 3
- Spring Web, Validation, Data JPA
- PostgreSQL for durable orders, payments, products, idempotency, and processed event tracking
- Redis cache for product detail reads
- Kafka for asynchronous payment request/result events and DLQ routing
- H2 for integration tests
- Swagger/OpenAPI at `/swagger-ui.html`

## Architecture

```text
Client
  |
  v
Spring Boot API
  |-- ProductController -> ProductService -> PostgreSQL
  |-- OrderController   -> OrderService   -> PostgreSQL
  |                        | atomic stock reservation
  |                        v
  |                      Product row
  |
  |-- PaymentController -> PaymentService -> PostgreSQL
                           |
                           v
                    Kafka: payment.requested
                           |
                           v
                    PaymentProcessor
                           |
                 +---------+----------+
                 |                    |
                 v                    v
        Kafka: payment.success  Kafka: payment.failed
                 |                    |
                 +---------+----------+
                           v
                    PaymentResultService
                           |
                           v
                  Confirm order or release inventory

Redis caches product detail responses.
Kafka listener failures retry 3 times, then route records to payment.dlt.
```

## Design Decisions

- The solution is a modular monolith with explicit event boundaries. This keeps local setup and evaluation simple while preserving the same contracts that would allow the payment processor to become a separate service later.
- Inventory reservation is protected by one atomic SQL update: stock is decremented only when the sale window is active and enough stock remains. This prevents overselling without relying on JVM locks.
- Idempotency is stored durably in PostgreSQL using `(scope, idempotency_key)` plus a SHA-256 payload hash. Reusing a key with a different payload returns a conflict.
- Duplicate payment requests for the same order return the existing payment instead of creating another payment row.
- Kafka result handling records processed event IDs before applying side effects, making duplicate event delivery safe.
- Orders expire through a scheduled job. Expired orders release reserved inventory.
- Redis is used for product detail caching, with a short TTL configured through `RedisCacheManager`.

## Assumptions

- One user may purchase a given product only once, regardless of order outcome.
- `saleStartTime` and `saleEndTime` are interpreted in the application server timezone because the input uses `LocalDateTime`.
- Payment simulation supports either random mode or `forceStatus` values of `SUCCESS` and `FAILED`.
- The payment gateway is emulated inside this app. In a larger deployment, `PaymentProcessor` can be extracted into its own Spring Boot service using the same Kafka topics.

## Tradeoffs

- Atomic SQL reservation was chosen over distributed locks. It is simpler, reliable with a relational database, and directly testable.
- The implementation uses Hibernate `ddl-auto=update` for ease of review. A production deployment should replace this with Flyway or Liquibase migrations.
- Kafka publishing is direct from the transaction path. For maximum production hardening, add the outbox pattern so events are published only after database commit.

## Run Locally

Prerequisites:

- Java 17+
- Maven
- Docker

Start infrastructure:

```bash
docker compose up -d
```

Run the app:

```bash
mvn spring-boot:run
```

Open:

- Swagger UI: `http://localhost:8080/swagger-ui.html`
- Health: `http://localhost:8080/actuator/health`

Run tests:

```bash
mvn test
```

## API Summary

Create product:

```http
POST /api/products
Content-Type: application/json

{
  "name": "iPhone 17",
  "price": 100000,
  "stock": 100,
  "saleStartTime": "2026-06-01T10:00:00",
  "saleEndTime": "2026-06-01T12:00:00"
}
```

Get product:

```http
GET /api/products/{id}
```

Create order:

```http
POST /api/orders
Idempotency-Key: ABC123
Content-Type: application/json

{
  "userId": 101,
  "productId": 1,
  "quantity": 2
}
```

Get order:

```http
GET /api/orders/{orderId}
```

Initiate payment:

```http
POST /api/payments
Idempotency-Key: PAY-ABC123
Content-Type: application/json

{
  "orderId": "ORD-1001",
  "amount": 200000,
  "paymentMethod": "UPI",
  "forceStatus": "SUCCESS"
}
```

Get payment:

```http
GET /api/payments/{paymentId}
```

## Test Coverage

The integration suite covers:

- Successful order/payment confirmation flow
- Payment failure and inventory release
- Duplicate payment request handling
- Idempotency key reuse with a different payload
- 50 concurrent users attempting to buy a product with stock 10, proving only 10 orders succeed and inventory never goes negative
