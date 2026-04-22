package com.ecommerce.common.events;

import java.time.Instant;
import java.util.UUID;

public sealed interface BaseEvent permits InventoryEvent, NotificationEvent, OrderEvent, PaymentEvent {
    UUID eventId();

    EventType eventType();

    Instant occurredAt();
}
