package com.ecommerce.payment.event;

import java.time.Instant;
import java.util.UUID;

import com.ecommerce.common.constants.KafkaTopics;
import com.ecommerce.common.events.EventType;
import com.ecommerce.common.events.PaymentEvent;
import com.ecommerce.payment.entity.PaymentEntity;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Component;

@Component
public class PaymentEventPublisher {
    private final KafkaTemplate<String, Object> kafkaTemplate;

    public PaymentEventPublisher(KafkaTemplate<String, Object> kafkaTemplate) {
        this.kafkaTemplate = kafkaTemplate;
    }

    public void publishProcessed(PaymentEntity payment) {
        publish(payment, EventType.PAYMENT_PROCESSED, payment.getStatus().name(), null);
    }

    public void publishFailed(PaymentEntity payment, String reason) {
        publish(payment, EventType.PAYMENT_FAILED, payment.getStatus().name(), reason);
    }

    public void publishRefunded(PaymentEntity payment) {
        publish(payment, EventType.PAYMENT_REFUNDED, "REFUNDED", null);
    }

    private void publish(PaymentEntity payment, EventType eventType, String status, String reason) {
        var event = new PaymentEvent(
                UUID.randomUUID(),
                eventType,
                Instant.now(),
                payment.getOrderId(),
                payment.getId(),
                payment.getUserId(),
                payment.getAmount(),
                status,
                reason
        );
        kafkaTemplate.send(KafkaTopics.PAYMENT_EVENTS, payment.getOrderId().toString(), event);
    }
}
