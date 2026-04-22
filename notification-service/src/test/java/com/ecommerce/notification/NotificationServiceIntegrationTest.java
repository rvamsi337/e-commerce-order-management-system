package com.ecommerce.notification;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

import com.ecommerce.common.constants.KafkaTopics;
import com.ecommerce.common.events.EventType;
import com.ecommerce.common.events.OrderEvent;
import com.ecommerce.common.events.OrderItemPayload;
import com.ecommerce.notification.repository.NotificationRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.containers.KafkaContainer;
import org.testcontainers.containers.MongoDBContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.utility.DockerImageName;

import static java.time.Instant.now;
import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

@Testcontainers(disabledWithoutDocker = true)
@SpringBootTest
@ActiveProfiles("test")
class NotificationServiceIntegrationTest {
    @Container
    static MongoDBContainer mongodb = new MongoDBContainer(DockerImageName.parse("mongo:7.0"));

    @Container
    static KafkaContainer kafka = new KafkaContainer(DockerImageName.parse("confluentinc/cp-kafka:7.6.1"));

    @DynamicPropertySource
    static void properties(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", mongodb::getReplicaSetUrl);
        registry.add("spring.data.mongodb.uri", mongodb::getReplicaSetUrl);
        registry.add("spring.kafka.bootstrap-servers", kafka::getBootstrapServers);
        registry.add("eureka.client.enabled", () -> false);
    }

    @Autowired
    private KafkaTemplate<String, Object> kafkaTemplate;

    @Autowired
    private NotificationRepository notificationRepository;

    @Test
    void notificationDeliveryOnOrderCompleted() {
        var orderId = UUID.randomUUID();
        var userId = UUID.randomUUID();
        var productId = UUID.randomUUID();

        // Simulate order completed
        var orderEvent = new OrderEvent(
                UUID.randomUUID(),
                EventType.ORDER_COMPLETED,
                now(),
                orderId,
                userId,
                BigDecimal.TEN,
                List.of(new OrderItemPayload(productId, 1, BigDecimal.TEN)),
                "COMPLETED",
                null
        );

        kafkaTemplate.send(KafkaTopics.ORDER_EVENTS, orderEvent);

        // Wait for notification
        await().atMost(java.time.Duration.ofSeconds(10)).until(() -> {
            var logs = notificationRepository.findByAggregateId(orderId.toString());
            return !logs.isEmpty();
        });

        var logs = notificationRepository.findByAggregateId(orderId.toString());
        assertThat(logs).hasSize(1);
        var log = logs.get(0);
        assertThat(log.getEventType()).isEqualTo("ORDER_COMPLETED");
        assertThat(log.getAggregateId()).isEqualTo(orderId.toString());
    }

    @Test
    void notificationDeliveryOnOrderCancelled() {
        var orderId = UUID.randomUUID();
        var userId = UUID.randomUUID();
        var productId = UUID.randomUUID();

        // Simulate order cancelled
        var orderEvent = new OrderEvent(
                UUID.randomUUID(),
                EventType.ORDER_CANCELLED,
                now(),
                orderId,
                userId,
                BigDecimal.TEN,
                List.of(new OrderItemPayload(productId, 1, BigDecimal.TEN)),
                "CANCELLED",
                "Payment failed"
        );

        kafkaTemplate.send(KafkaTopics.ORDER_EVENTS, orderEvent);

        // Wait for notification
        await().atMost(java.time.Duration.ofSeconds(10)).until(() -> {
            var logs = notificationRepository.findByAggregateId(orderId.toString());
            return !logs.isEmpty();
        });

        var logs = notificationRepository.findByAggregateId(orderId.toString());
        assertThat(logs).hasSize(1);
        var log = logs.get(0);
        assertThat(log.getEventType()).isEqualTo("ORDER_CANCELLED");
        assertThat(log.getAggregateId()).isEqualTo(orderId.toString());
    }
}
