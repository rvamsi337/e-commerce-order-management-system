package com.ecommerce.order.event;

import java.time.Instant;
import java.util.UUID;

import com.ecommerce.common.constants.KafkaTopics;
import com.ecommerce.common.events.EventType;
import com.ecommerce.common.events.PaymentEvent;
import com.ecommerce.order.entity.OrderEntity;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Component;

@Component
public class PaymentEventPublisher {
    private final KafkaTemplate<String, Object> kafkaTemplate;

    public PaymentEventPublisher(KafkaTemplate<String, Object> kafkaTemplate) {
        this.kafkaTemplate = kafkaTemplate;
    }

    public void publishRefundRequested(OrderEntity order) {
        var event = new PaymentEvent(
                UUID.randomUUID(),
                EventType.REFUND_PAYMENT_REQUESTED,
                Instant.now(),
                order.getId(),
                UUID.randomUUID(),
                order.getUserId(),
                order.getTotalAmount(),
                "REFUND",
                null
        );
        kafkaTemplate.send(KafkaTopics.PAYMENT_EVENTS, event);
    }
}
