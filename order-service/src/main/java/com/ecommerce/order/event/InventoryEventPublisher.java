package com.ecommerce.order.event;

import java.time.Instant;
import java.util.UUID;

import com.ecommerce.common.constants.KafkaTopics;
import com.ecommerce.common.events.EventType;
import com.ecommerce.common.events.InventoryEvent;
import com.ecommerce.common.events.OrderItemPayload;
import com.ecommerce.order.entity.OrderEntity;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Component;

@Component
public class InventoryEventPublisher {
    private final KafkaTemplate<String, Object> kafkaTemplate;

    public InventoryEventPublisher(KafkaTemplate<String, Object> kafkaTemplate) {
        this.kafkaTemplate = kafkaTemplate;
    }

    public void publishReserveRequested(OrderEntity order) {
        var items = order.getItems().stream()
                .map(item -> new OrderItemPayload(item.getProductId(), item.getQuantity(), item.getUnitPrice()))
                .toList();
        var event = new InventoryEvent(
                UUID.randomUUID(),
                EventType.INVENTORY_RESERVE_REQUESTED,
                Instant.now(),
                order.getId(),
                order.getUserId(),
                items,
                "REQUESTED",
                null
        );
        kafkaTemplate.send(KafkaTopics.INVENTORY_EVENTS, order.getId().toString(), event);
    }
}