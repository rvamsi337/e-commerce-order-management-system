package com.ecommerce.notification.event;

import java.util.Map;
import java.util.UUID;

import com.ecommerce.common.events.InventoryEvent;
import com.ecommerce.common.events.OrderEvent;
import com.ecommerce.common.events.PaymentEvent;
import com.ecommerce.notification.service.NotificationApplicationService;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;

import static com.ecommerce.common.constants.KafkaTopics.INVENTORY_EVENTS;
import static com.ecommerce.common.constants.KafkaTopics.ORDER_EVENTS;
import static com.ecommerce.common.constants.KafkaTopics.PAYMENT_EVENTS;

@Component
public class NotificationSagaListener {
    private final ObjectMapper objectMapper;
    private final NotificationApplicationService notificationApplicationService;

    public NotificationSagaListener(ObjectMapper objectMapper, NotificationApplicationService notificationApplicationService) {
        this.objectMapper = objectMapper;
        this.notificationApplicationService = notificationApplicationService;
    }

    @KafkaListener(topics = ORDER_EVENTS)
    void onOrder(String payload) throws Exception {
        var event = objectMapper.readValue(payload, OrderEvent.class);
        notificationApplicationService.store(event.orderId().toString(), event.eventType().name(), "customer-" + event.userId(), buildPayload(event.status(), event.reason()));
    }

    @KafkaListener(topics = PAYMENT_EVENTS)
    void onPayment(String payload) throws Exception {
        var event = objectMapper.readValue(payload, PaymentEvent.class);
        notificationApplicationService.store(event.orderId().toString(), event.eventType().name(), "customer-" + event.userId(), buildPayload(event.status(), event.reason()));
    }

    @KafkaListener(topics = INVENTORY_EVENTS)
    void onInventory(String payload) throws Exception {
        var event = objectMapper.readValue(payload, InventoryEvent.class);
        notificationApplicationService.store(event.orderId().toString(), event.eventType().name(), "customer-" + event.userId(), buildPayload(event.status(), event.reason()));
    }

    private Map<String, Object> buildPayload(String status, String reason) {
        var payload = new java.util.HashMap<String, Object>();
        payload.put("status", status);
        payload.put("reason", reason);
        return payload;
    }
}
