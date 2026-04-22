package com.ecommerce.order.controller;

import java.util.UUID;

import com.ecommerce.common.dto.ApiResponse;
import com.ecommerce.order.dto.CreateOrderRequest;
import com.ecommerce.order.dto.OrderResponse;
import com.ecommerce.order.service.OrderApplicationService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/orders")
public class OrderController {
    private final OrderApplicationService orderApplicationService;

    public OrderController(OrderApplicationService orderApplicationService) {
        this.orderApplicationService = orderApplicationService;
    }

    @PostMapping
    ApiResponse<OrderResponse> create(@RequestHeader("X-User-Id") UUID userId,
                                      @RequestBody CreateOrderRequest request) {
        return ApiResponse.success("Order created", orderApplicationService.create(userId, request));
    }

    @GetMapping("/{orderId}")
    ApiResponse<OrderResponse> get(@PathVariable UUID orderId) {
        return ApiResponse.success("Order fetched", orderApplicationService.get(orderId));
    }
}
