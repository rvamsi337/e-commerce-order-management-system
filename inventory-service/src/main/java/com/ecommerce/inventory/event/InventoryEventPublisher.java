package com.ecommerce.inventory.event;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

import com.ecommerce.common.constants.KafkaTopics;
import com.ecommerce.common.events.EventType;
import com.ecommerce.common.events.InventoryEvent;
import com.ecommerce.common.events.OrderEvent;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Component;

@Component
public class InventoryEventPublisher {
    private final KafkaTemplate<String, Object> kafkaTemplate;

    public InventoryEventPublisher(KafkaTemplate<String, Object> kafkaTemplate) {
        this.kafkaTemplate = kafkaTemplate;
    }

    public void publishReserved(InventoryEvent inventoryEvent) {
        publish(inventoryEvent, EventType.INVENTORY_RESERVED, "RESERVED", null);
    }

    public void publishFailed(InventoryEvent inventoryEvent, String reason) {
        publish(inventoryEvent, EventType.INVENTORY_RESERVATION_FAILED, "FAILED", reason);
    }

    private void publish(InventoryEvent inventoryEvent, EventType eventType, String status, String reason) {
        var event = new InventoryEvent(
                UUID.randomUUID(),
                eventType,
                Instant.now(),
                inventoryEvent.orderId(),
                inventoryEvent.userId(),
                inventoryEvent.items(),
                status,
                reason
        );
        kafkaTemplate.send(KafkaTopics.INVENTORY_EVENTS, inventoryEvent.orderId().toString(), event);
    }
}
