package com.flashsale;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.TestConstructor;

import com.appdeft.common.BusinessException;
import com.appdeft.event.PaymentResultEvent;
import com.appdeft.event.ProcessedEventRepository;
import com.appdeft.idempotency.IdempotencyService;
import com.appdeft.order.OrderDtos;
import com.appdeft.order.OrderRepository;
import com.appdeft.order.OrderService;
import com.appdeft.order.OrderStatus;
import com.appdeft.payment.PaymentDtos;
import com.appdeft.payment.PaymentRepository;
import com.appdeft.payment.PaymentResultService;
import com.appdeft.payment.PaymentService;
import com.appdeft.payment.PaymentStatus;
import com.appdeft.product.ProductDtos;
import com.appdeft.product.ProductRepository;
import com.appdeft.product.ProductService;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@SpringBootTest
@ActiveProfiles("test")
@TestConstructor(autowireMode = TestConstructor.AutowireMode.ALL)
class FlashSalePlatformIntegrationTest {
    private final ProductService productService;
    private final OrderService orderService;
    private final PaymentService paymentService;
    private final PaymentResultService paymentResultService;
    private final IdempotencyService idempotencyService;
    private final ProductRepository productRepository;
    private final OrderRepository orderRepository;
    private final PaymentRepository paymentRepository;
    private final ProcessedEventRepository processedEventRepository;

    FlashSalePlatformIntegrationTest(ProductService productService,
                                     OrderService orderService,
                                     PaymentService paymentService,
                                     PaymentResultService paymentResultService,
                                     IdempotencyService idempotencyService,
                                     ProductRepository productRepository,
                                     OrderRepository orderRepository,
                                     PaymentRepository paymentRepository,
                                     ProcessedEventRepository processedEventRepository) {
        this.productService = productService;
        this.orderService = orderService;
        this.paymentService = paymentService;
        this.paymentResultService = paymentResultService;
        this.idempotencyService = idempotencyService;
        this.productRepository = productRepository;
        this.orderRepository = orderRepository;
        this.paymentRepository = paymentRepository;
        this.processedEventRepository = processedEventRepository;
    }

    @BeforeEach
    void cleanDatabase() {
        processedEventRepository.deleteAll();
        paymentRepository.deleteAll();
        orderRepository.deleteAll();
        productRepository.deleteAll();
    }

    @Test
    void successfulOrderFlowConfirmsOrderAndCommitsInventory() {
        var product = createActiveProduct(5);
        var order = orderService.create(new OrderDtos.CreateOrderRequest(101L, product.id(), 2));
        var payment = paymentService.initiate(new PaymentDtos.InitiatePaymentRequest(order.orderId(), order.amount(), "UPI", "SUCCESS"));

        paymentResultService.applySuccess(new PaymentResultEvent(
                UUID.randomUUID().toString(),
                "source-1",
                order.orderId(),
                payment.paymentId(),
                "SUCCESS",
                "GW-OK",
                Instant.now()
        ));

        assertThat(orderService.get(order.orderId()).status()).isEqualTo(OrderStatus.CONFIRMED);
        assertThat(paymentService.get(payment.paymentId()).status()).isEqualTo(PaymentStatus.SUCCESS);
        var savedProduct = productRepository.findById(product.id()).orElseThrow();
        assertThat(savedProduct.getAvailableStock()).isEqualTo(3);
        assertThat(savedProduct.getReservedStock()).isZero();
    }

    @Test
    void paymentFailureMarksOrderAndReleasesInventory() {
        var product = createActiveProduct(5);
        var order = orderService.create(new OrderDtos.CreateOrderRequest(102L, product.id(), 2));
        var payment = paymentService.initiate(new PaymentDtos.InitiatePaymentRequest(order.orderId(), order.amount(), "CARD", "FAILED"));

        paymentResultService.applyFailure(new PaymentResultEvent(
                UUID.randomUUID().toString(),
                "source-2",
                order.orderId(),
                payment.paymentId(),
                "FAILED",
                "GW-FAIL",
                Instant.now()
        ));

        assertThat(orderService.get(order.orderId()).status()).isEqualTo(OrderStatus.PAYMENT_FAILED);
        assertThat(paymentService.get(payment.paymentId()).status()).isEqualTo(PaymentStatus.FAILED);
        var savedProduct = productRepository.findById(product.id()).orElseThrow();
        assertThat(savedProduct.getAvailableStock()).isEqualTo(5);
        assertThat(savedProduct.getReservedStock()).isZero();
    }

    @Test
    void duplicatePaymentRequestReturnsExistingPayment() {
        var product = createActiveProduct(5);
        var order = orderService.create(new OrderDtos.CreateOrderRequest(103L, product.id(), 1));

        var first = paymentService.initiate(new PaymentDtos.InitiatePaymentRequest(order.orderId(), order.amount(), "UPI", null));
        var second = paymentService.initiate(new PaymentDtos.InitiatePaymentRequest(order.orderId(), order.amount(), "UPI", null));

        assertThat(second.paymentId()).isEqualTo(first.paymentId());
        assertThat(paymentRepository.count()).isEqualTo(1);
    }

    @Test
    void sameIdempotencyKeyWithDifferentPayloadIsRejected() {
        var firstPayload = new OrderDtos.CreateOrderRequest(201L, 1L, 1);
        var secondPayload = new OrderDtos.CreateOrderRequest(201L, 1L, 2);
        var response = new OrderDtos.OrderResponse("ORD-1", 201L, 1L, 1, BigDecimal.TEN, OrderStatus.PENDING, Instant.now(), Instant.now());

        idempotencyService.save("create-order", "ABC123", firstPayload, response, 201);

        assertThat(idempotencyService.replayIfPresent("create-order", "ABC123", firstPayload)).isPresent();
        assertThatThrownBy(() -> idempotencyService.replayIfPresent("create-order", "ABC123", secondPayload))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("different payload");
    }

    @Test
    void concurrentOrdersNeverOversellInventory() throws Exception {
        var product = createActiveProduct(10);
        var executor = Executors.newFixedThreadPool(20);
        var start = new CountDownLatch(1);
        var done = new CountDownLatch(50);
        var successes = new AtomicInteger();
        List<Throwable> unexpected = new ArrayList<>();

        for (long userId = 1; userId <= 50; userId++) {
            long currentUser = userId;
            executor.submit(() -> {
                try {
                    start.await(5, TimeUnit.SECONDS);
                    orderService.create(new OrderDtos.CreateOrderRequest(currentUser, product.id(), 1));
                    successes.incrementAndGet();
                } catch (BusinessException expectedWhenSoldOut) {
                    // Sold out requests are expected once the ten units are reserved.
                } catch (Throwable ex) {
                    synchronized (unexpected) {
                        unexpected.add(ex);
                    }
                } finally {
                    done.countDown();
                }
            });
        }

        start.countDown();
        assertThat(done.await(20, TimeUnit.SECONDS)).isTrue();
        executor.shutdownNow();

        assertThat(unexpected).isEmpty();
        assertThat(successes.get()).isEqualTo(10);
        var savedProduct = productRepository.findById(product.id()).orElseThrow();
        assertThat(savedProduct.getAvailableStock()).isZero();
        assertThat(savedProduct.getReservedStock()).isEqualTo(10);
        assertThat(orderRepository.count()).isEqualTo(10);
    }

    private ProductDtos.ProductResponse createActiveProduct(int stock) {
        return productService.create(new ProductDtos.CreateProductRequest(
                "iPhone 17",
                BigDecimal.valueOf(100000),
                stock,
                LocalDateTime.now().minusMinutes(1),
                LocalDateTime.now().plusHours(1)
        ));
    }
}
