package com.ecommerce.payment.event;

import com.ecommerce.common.events.EventType;
import com.ecommerce.common.events.OrderEvent;
import com.ecommerce.payment.service.PaymentApplicationService;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;

import static com.ecommerce.common.constants.KafkaTopics.ORDER_EVENTS;

@Component
public class PaymentSagaListener {
    private final ObjectMapper objectMapper;
    private final PaymentApplicationService paymentApplicationService;

    public PaymentSagaListener(ObjectMapper objectMapper, PaymentApplicationService paymentApplicationService) {
        this.objectMapper = objectMapper;
        this.paymentApplicationService = paymentApplicationService;
    }

    @KafkaListener(topics = ORDER_EVENTS)
    void onOrderEvent(String payload) throws Exception {
        var event = objectMapper.readValue(payload, OrderEvent.class);
        if (event.eventType() == EventType.ORDER_CREATED) {
            paymentApplicationService.processOrder(event);
        }
        if (event.eventType() == EventType.ORDER_CANCELLED) {
            paymentApplicationService.compensate(event);
        }
    }
}
