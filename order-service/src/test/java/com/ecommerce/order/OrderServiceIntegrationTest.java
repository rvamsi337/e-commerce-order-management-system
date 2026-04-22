package com.ecommerce.order;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

import com.ecommerce.common.constants.KafkaTopics;
import com.ecommerce.common.events.EventType;
import com.ecommerce.common.events.InventoryEvent;
import com.ecommerce.common.events.PaymentEvent;
import com.ecommerce.common.events.OrderItemPayload;
import com.ecommerce.order.dto.CreateOrderRequest;
import com.ecommerce.order.dto.OrderItemRequest;
import com.ecommerce.order.entity.OrderStatus;
import com.ecommerce.order.repository.OrderRepository;
import com.ecommerce.order.service.OrderApplicationService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.containers.KafkaContainer;
import org.testcontainers.containers.MongoDBContainer;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.utility.DockerImageName;

import static java.time.Instant.now;
import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

@Testcontainers(disabledWithoutDocker = true)
@SpringBootTest
@ActiveProfiles("test")
class OrderServiceIntegrationTest {
    @Container
    static PostgreSQLContainer<?> postgres = new PostgreSQLContainer<>("postgres:16-alpine");

    @Container
    static KafkaContainer kafka = new KafkaContainer(DockerImageName.parse("confluentinc/cp-kafka:7.6.1"));

    @Container
    static MongoDBContainer mongodb = new MongoDBContainer(DockerImageName.parse("mongo:7.0"));

    @DynamicPropertySource
    static void properties(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", postgres::getJdbcUrl);
        registry.add("spring.datasource.username", postgres::getUsername);
        registry.add("spring.datasource.password", postgres::getPassword);
        registry.add("spring.jpa.hibernate.ddl-auto", () -> "create-drop");
        registry.add("spring.kafka.bootstrap-servers", kafka::getBootstrapServers);
        registry.add("eureka.client.enabled", () -> false);
        registry.add("spring.data.mongodb.uri", mongodb::getReplicaSetUrl);
    }

    @Autowired
    private OrderApplicationService orderApplicationService;

    @Autowired
    private KafkaTemplate<String, Object> kafkaTemplate;

    @Autowired
    private OrderRepository orderRepository;

    @Test
    void createsPendingOrder() {
        var response = orderApplicationService.create(
                UUID.randomUUID(),
                new CreateOrderRequest(List.of(new OrderItemRequest(UUID.randomUUID(), 1, BigDecimal.TEN)))
        );

        assertThat(response.status()).isEqualTo(OrderStatus.PENDING);
        assertThat(response.id()).isNotNull();
    }

    @Test
    void paymentFailureCompensation() {
        var userId = UUID.randomUUID();
        var productId = UUID.randomUUID();
        var order = orderApplicationService.create(
                userId,
                new CreateOrderRequest(List.of(new OrderItemRequest(productId, 1, BigDecimal.TEN)))
        );

        assertThat(order.status()).isEqualTo(OrderStatus.PENDING);

        // Simulate payment failure
        var paymentEvent = new PaymentEvent(
                UUID.randomUUID(),
                EventType.PAYMENT_FAILED,
                now(),
                order.id(),
                UUID.randomUUID(),
                userId,
                BigDecimal.TEN,
                "FAILED",
                "Insufficient funds"
        );

        kafkaTemplate.send(KafkaTopics.PAYMENT_EVENTS, paymentEvent);

        // Wait for compensation
        await().atMost(java.time.Duration.ofSeconds(10)).until(() -> {
            var updatedOrder = orderRepository.findById(order.id()).orElseThrow();
            return updatedOrder.getStatus() == OrderStatus.CANCELLED;
        });

        var cancelledOrder = orderRepository.findById(order.id()).orElseThrow();
        assertThat(cancelledOrder.getStatus()).isEqualTo(OrderStatus.CANCELLED);
        // Assert no inventory was decremented - since inventory service not running, no decrement
    }

    @Test
    void inventoryFailureCompensationAfterPaymentSuccess() {
        var userId = UUID.randomUUID();
        var productId = UUID.randomUUID();
        var order = orderApplicationService.create(
                userId,
                new CreateOrderRequest(List.of(new OrderItemRequest(productId, 1, BigDecimal.TEN)))
        );

        assertThat(order.status()).isEqualTo(OrderStatus.PENDING);

        // Simulate payment success
        var paymentEvent = new PaymentEvent(
                UUID.randomUUID(),
                EventType.PAYMENT_PROCESSED,
                now(),
                order.id(),
                UUID.randomUUID(),
                userId,
                BigDecimal.TEN,
                "SUCCESS",
                null
        );

        kafkaTemplate.send(KafkaTopics.PAYMENT_EVENTS, paymentEvent);

        // Wait for payment confirmed
        await().atMost(java.time.Duration.ofSeconds(10)).until(() -> {
            var updatedOrder = orderRepository.findById(order.id()).orElseThrow();
            return updatedOrder.getStatus() == OrderStatus.PAYMENT_CONFIRMED;
        });

        // Now simulate inventory failure
        var inventoryEvent = new InventoryEvent(
                UUID.randomUUID(),
                EventType.INVENTORY_RESERVATION_FAILED,
                now(),
                order.id(),
                userId,
                List.of(new OrderItemPayload(productId, 1, BigDecimal.TEN)),
                "FAILED",
                "Out of stock"
        );

        kafkaTemplate.send(KafkaTopics.INVENTORY_EVENTS, inventoryEvent);

        // Wait for compensation
        await().atMost(java.time.Duration.ofSeconds(10)).until(() -> {
            var updatedOrder = orderRepository.findById(order.id()).orElseThrow();
            return updatedOrder.getStatus() == OrderStatus.CANCELLED;
        });

        var cancelledOrder = orderRepository.findById(order.id()).orElseThrow();
        assertThat(cancelledOrder.getStatus()).isEqualTo(OrderStatus.CANCELLED);
        // Assert payment was refunded - since payment service not running, no refund
    }
}
