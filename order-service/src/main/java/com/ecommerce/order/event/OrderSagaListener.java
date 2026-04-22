package com.ecommerce.order.event;

import java.util.UUID;

import com.ecommerce.common.events.EventType;
import com.ecommerce.common.events.InventoryEvent;
import com.ecommerce.common.events.PaymentEvent;
import com.ecommerce.order.service.OrderApplicationService;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;

import static com.ecommerce.common.constants.KafkaTopics.INVENTORY_EVENTS;
import static com.ecommerce.common.constants.KafkaTopics.PAYMENT_EVENTS;

@Component
public class OrderSagaListener {
    private final ObjectMapper objectMapper;
    private final OrderApplicationService orderApplicationService;

    public OrderSagaListener(ObjectMapper objectMapper, OrderApplicationService orderApplicationService) {
        this.objectMapper = objectMapper;
        this.orderApplicationService = orderApplicationService;
    }

    @KafkaListener(topics = PAYMENT_EVENTS)
    void onPaymentEvent(String payload) throws Exception {
        var event = objectMapper.readValue(payload, PaymentEvent.class);
        switch (event.eventType()) {
            case PAYMENT_PROCESSED -> orderApplicationService.handlePaymentProcessed(event.orderId());
            case PAYMENT_FAILED -> orderApplicationService.handlePaymentFailed(event.orderId(), event.reason());
            case REFUND_PAYMENT_REQUESTED, PAYMENT_REFUNDED -> {
                // Order Service does not react to these payment events.
            }
            default -> {
                // Ignore unrelated events on the shared topic.
            }
        }
    }

    @KafkaListener(topics = INVENTORY_EVENTS)
    void onInventoryEvent(String payload) throws Exception {
        var event = objectMapper.readValue(payload, InventoryEvent.class);
        switch (event.eventType()) {
            case INVENTORY_RESERVED -> orderApplicationService.handleInventoryReserved(event.orderId());
            case INVENTORY_RESERVATION_FAILED ->
                    orderApplicationService.handleInventoryReservationFailed(event.orderId(), event.reason());
            case INVENTORY_RESERVE_REQUESTED -> {
                // Order Service publishes this command but does not consume it.
            }
            default -> {
                // Ignore unrelated events on the shared topic.
            }
        }
    }
}
