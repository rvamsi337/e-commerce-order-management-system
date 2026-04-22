package com.ecommerce.common.events;

import java.time.Instant;
import java.util.Map;
import java.util.UUID;

public record NotificationEvent(
        UUID eventId,
        EventType eventType,
        Instant occurredAt,
        UUID aggregateId,
        String channel,
        String recipient,
        String template,
        Map<String, Object> payload
) implements BaseEvent {
}
