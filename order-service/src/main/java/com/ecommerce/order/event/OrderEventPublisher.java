package com.ecommerce.order.event;

import java.time.Instant;
import java.util.UUID;

import com.ecommerce.common.constants.KafkaTopics;
import com.ecommerce.common.events.EventType;
import com.ecommerce.common.events.OrderEvent;
import com.ecommerce.common.events.OrderItemPayload;
import com.ecommerce.order.entity.OrderEntity;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Component;

@Component
public class OrderEventPublisher {
    private final KafkaTemplate<String, Object> kafkaTemplate;

    public OrderEventPublisher(KafkaTemplate<String, Object> kafkaTemplate) {
        this.kafkaTemplate = kafkaTemplate;
    }

    public void publishCreated(OrderEntity order) {
        publish(order, EventType.ORDER_CREATED, order.getFailureReason());
    }

    public void publishCancelled(OrderEntity order) {
        publish(order, EventType.ORDER_CANCELLED, order.getFailureReason());
    }

    public void publishCompleted(OrderEntity order) {
        publish(order, EventType.ORDER_COMPLETED, null);
    }

    private void publish(OrderEntity order, EventType eventType, String reason) {
        var items = order.getItems().stream()
                .map(item -> new OrderItemPayload(item.getProductId(), item.getQuantity(), item.getUnitPrice()))
                .toList();
        var event = new OrderEvent(
                UUID.randomUUID(),
                eventType,
                Instant.now(),
                order.getId(),
                order.getUserId(),
                order.getTotalAmount(),
                items,
                order.getStatus().name(),
                reason
        );
        kafkaTemplate.send(KafkaTopics.ORDER_EVENTS, order.getId().toString(), event);
    }
}
