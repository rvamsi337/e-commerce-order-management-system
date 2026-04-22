package com.ecommerce.common.events;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

public record OrderEvent(
        UUID eventId,
        EventType eventType,
        Instant occurredAt,
        UUID orderId,
        UUID userId,
        BigDecimal totalAmount,
        List<OrderItemPayload> items,
        String status,
        String reason
) implements BaseEvent {
}
