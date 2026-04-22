package com.ecommerce.order;

import java.math.BigDecimal;
import java.time.Duration;
import java.util.List;
import java.util.UUID;
import java.util.stream.StreamSupport;

import com.ecommerce.common.constants.KafkaTopics;
import com.ecommerce.common.events.EventType;
import com.ecommerce.common.events.InventoryEvent;
import com.ecommerce.common.events.OrderEvent;
import com.ecommerce.common.events.OrderItemPayload;
import com.ecommerce.common.events.PaymentEvent;
import com.ecommerce.order.dto.CreateOrderRequest;
import com.ecommerce.order.dto.OrderItemRequest;
import com.ecommerce.order.entity.OrderStatus;
import com.ecommerce.order.repository.OrderRepository;
import com.ecommerce.order.service.OrderApplicationService;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.apache.kafka.clients.consumer.Consumer;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.kafka.core.ConsumerFactory;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.containers.KafkaContainer;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.lifecycle.Startables;
import org.testcontainers.utility.DockerImageName;

import static java.time.Instant.now;
import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

@SpringBootTest
@ActiveProfiles("test")
class NotificationIntegrationTest {

    static PostgreSQLContainer<?> postgres = new PostgreSQLContainer<>("postgres:16-alpine")
            .withDatabaseName("orderdb")
            .withUsername("ecommerce")
            .withPassword("ecommerce");

    static KafkaContainer kafka = new KafkaContainer(DockerImageName.parse("confluentinc/cp-kafka:7.6.1"));

    static {
        Startables.deepStart(postgres, kafka).join();
    }

    @DynamicPropertySource
    static void properties(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", postgres::getJdbcUrl);
        registry.add("spring.datasource.username", postgres::getUsername);
        registry.add("spring.datasource.password", postgres::getPassword);
        registry.add("spring.jpa.hibernate.ddl-auto", () -> "create-drop");
        registry.add("spring.kafka.bootstrap-servers", kafka::getBootstrapServers);
        registry.add("eureka.client.enabled", () -> false);
    }

    @Autowired
    private OrderApplicationService orderApplicationService;

    @Autowired
    private KafkaTemplate<String, Object> kafkaTemplate;

    @Autowired
    private OrderRepository orderRepository;

    @Autowired
    private ConsumerFactory<String, String> consumerFactory;

    @Autowired
    private ObjectMapper objectMapper;

    @Test
    void completedOrderPublishesOrderCompletedEvent() {
        var userId = UUID.randomUUID();
        var productId = UUID.randomUUID();

        try (var consumer = createOrderEventsConsumer()) {
            var order = orderApplicationService.create(
                    userId,
                    new CreateOrderRequest(List.of(new OrderItemRequest(productId, 1, BigDecimal.TEN)))
            );

            assertThat(order.status()).isEqualTo(OrderStatus.PENDING);

            kafkaTemplate.send(KafkaTopics.PAYMENT_EVENTS, new PaymentEvent(
                    UUID.randomUUID(),
                    EventType.PAYMENT_PROCESSED,
                    now(),
                    order.id(),
                    UUID.randomUUID(),
                    userId,
                    BigDecimal.TEN,
                    "SUCCESS",
                    null
            ));

            await().atMost(Duration.ofSeconds(10)).until(() ->
                    orderRepository.findById(order.id()).orElseThrow().getStatus() == OrderStatus.PAYMENT_CONFIRMED
            );

            kafkaTemplate.send(KafkaTopics.INVENTORY_EVENTS, new InventoryEvent(
                    UUID.randomUUID(),
                    EventType.INVENTORY_RESERVED,
                    now(),
                    order.id(),
                    userId,
                    List.of(new OrderItemPayload(productId, 1, BigDecimal.TEN)),
                    "SUCCESS",
                    null
            ));

            await().atMost(Duration.ofSeconds(10)).until(() ->
                    orderRepository.findById(order.id()).orElseThrow().getStatus() == OrderStatus.COMPLETED
            );

            var completedEvent = awaitOrderEvent(consumer, order.id(), EventType.ORDER_COMPLETED);
            assertThat(completedEvent.status()).isEqualTo(OrderStatus.COMPLETED.name());
            assertThat(completedEvent.reason()).isNull();
        }
    }

    @Test
    void paymentFailurePublishesOrderCancelledEvent() {
        var userId = UUID.randomUUID();
        var productId = UUID.randomUUID();

        try (var consumer = createOrderEventsConsumer()) {
            var order = orderApplicationService.create(
                    userId,
                    new CreateOrderRequest(List.of(new OrderItemRequest(productId, 1, BigDecimal.TEN)))
            );

            assertThat(order.status()).isEqualTo(OrderStatus.PENDING);

            kafkaTemplate.send(KafkaTopics.PAYMENT_EVENTS, new PaymentEvent(
                    UUID.randomUUID(),
                    EventType.PAYMENT_FAILED,
                    now(),
                    order.id(),
                    UUID.randomUUID(),
                    userId,
                    BigDecimal.TEN,
                    "FAILED",
                    "Insufficient funds"
            ));

            await().atMost(Duration.ofSeconds(10)).until(() ->
                    orderRepository.findById(order.id()).orElseThrow().getStatus() == OrderStatus.CANCELLED
            );

            var cancelledEvent = awaitOrderEvent(consumer, order.id(), EventType.ORDER_CANCELLED);
            assertThat(cancelledEvent.status()).isEqualTo(OrderStatus.CANCELLED.name());
            assertThat(cancelledEvent.reason()).isEqualTo("Insufficient funds");
        }
    }

    private Consumer<String, String> createOrderEventsConsumer() {
        var consumer = consumerFactory.createConsumer("notification-test-" + UUID.randomUUID(), "client-" + UUID.randomUUID());
        consumer.subscribe(List.of(KafkaTopics.ORDER_EVENTS));
        consumer.poll(Duration.ofSeconds(1));
        return consumer;
    }

    private OrderEvent awaitOrderEvent(Consumer<String, String> consumer, UUID orderId, EventType eventType) {
        var eventHolder = new java.util.concurrent.atomic.AtomicReference<OrderEvent>();
        await().atMost(Duration.ofSeconds(10)).until(() -> {
            StreamSupport.stream(consumer.poll(Duration.ofMillis(500)).records(KafkaTopics.ORDER_EVENTS).spliterator(), false)
                    .map(record -> readOrderEvent(record.value()))
                    .filter(event -> orderId.equals(event.orderId()) && eventType == event.eventType())
                    .findFirst()
                    .ifPresent(eventHolder::set);
            return eventHolder.get() != null;
        });
        return eventHolder.get();
    }

    private OrderEvent readOrderEvent(String payload) {
        try {
            return objectMapper.readValue(payload, OrderEvent.class);
        } catch (Exception exception) {
            throw new IllegalStateException("Failed to deserialize order event", exception);
        }
    }
}
