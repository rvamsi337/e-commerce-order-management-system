package com.ecommerce.order.dto;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

import com.ecommerce.order.entity.OrderStatus;

public record OrderResponse(
        UUID id,
        UUID userId,
        BigDecimal totalAmount,
        OrderStatus status,
        String failureReason,
        Instant createdAt,
        Instant updatedAt,
        List<OrderItemRequest> items
) {
}
