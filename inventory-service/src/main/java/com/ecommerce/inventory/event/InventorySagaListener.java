package com.ecommerce.inventory.event;

import com.ecommerce.common.events.EventType;
import com.ecommerce.common.events.InventoryEvent;
import com.ecommerce.inventory.service.InventoryApplicationService;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;

import static com.ecommerce.common.constants.KafkaTopics.INVENTORY_EVENTS;
import static com.ecommerce.common.constants.KafkaTopics.ORDER_EVENTS;

@Component
public class InventorySagaListener {
    private final ObjectMapper objectMapper;
    private final InventoryApplicationService inventoryApplicationService;

    public InventorySagaListener(ObjectMapper objectMapper, InventoryApplicationService inventoryApplicationService) {
        this.objectMapper = objectMapper;
        this.inventoryApplicationService = inventoryApplicationService;
    }

    @KafkaListener(topics = INVENTORY_EVENTS)
    void onInventoryEvent(String payload) throws Exception {
        var event = objectMapper.readValue(payload, InventoryEvent.class);
        if (event.eventType() == EventType.INVENTORY_RESERVE_REQUESTED) {
            inventoryApplicationService.reserve(event);
        }
    }
}
