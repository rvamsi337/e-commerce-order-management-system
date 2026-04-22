package com.ecommerce.common.events;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

public record InventoryEvent(
        UUID eventId,
        EventType eventType,
        Instant occurredAt,
        UUID orderId,
        UUID userId,
        List<OrderItemPayload> items,
        String status,
        String reason
) implements BaseEvent {
}
