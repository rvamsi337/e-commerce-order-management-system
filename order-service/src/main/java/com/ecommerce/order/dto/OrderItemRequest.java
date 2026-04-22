package com.ecommerce.order.dto;

import java.math.BigDecimal;
import java.util.UUID;

public record OrderItemRequest(
        UUID productId,
        Integer quantity,
        BigDecimal unitPrice
) {
}
