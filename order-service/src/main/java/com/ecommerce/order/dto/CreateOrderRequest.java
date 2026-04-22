package com.ecommerce.order.dto;

import java.util.List;

public record CreateOrderRequest(List<OrderItemRequest> items) {
}
