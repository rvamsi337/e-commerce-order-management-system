package com.ecommerce.order.service;

import java.math.BigDecimal;
import java.util.UUID;

import com.ecommerce.order.dto.CreateOrderRequest;
import com.ecommerce.order.dto.OrderItemRequest;
import com.ecommerce.order.dto.OrderResponse;
import com.ecommerce.order.entity.OrderEntity;
import com.ecommerce.order.entity.OrderLine;
import com.ecommerce.order.entity.OrderStatus;
import com.ecommerce.order.event.InventoryEventPublisher;
import com.ecommerce.order.event.OrderEventPublisher;
import com.ecommerce.order.event.PaymentEventPublisher;
import com.ecommerce.order.repository.OrderRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
public class OrderApplicationService {
    private final OrderRepository orderRepository;
    private final OrderEventPublisher orderEventPublisher;
    private final InventoryEventPublisher inventoryEventPublisher;
    private final PaymentEventPublisher paymentEventPublisher;

    public OrderApplicationService(OrderRepository orderRepository, OrderEventPublisher orderEventPublisher, InventoryEventPublisher inventoryEventPublisher, PaymentEventPublisher paymentEventPublisher) {
        this.orderRepository = orderRepository;
        this.orderEventPublisher = orderEventPublisher;
        this.inventoryEventPublisher = inventoryEventPublisher;
        this.paymentEventPublisher = paymentEventPublisher;
    }

    @Transactional
    public OrderResponse create(UUID userId, CreateOrderRequest request) {
        var order = new OrderEntity();
        order.setUserId(userId);
        order.setStatus(OrderStatus.PENDING);
        request.items().forEach(item -> order.getItems().add(toLine(item)));
        order.setTotalAmount(request.items().stream()
                .map(item -> item.unitPrice().multiply(BigDecimal.valueOf(item.quantity())))
                .reduce(BigDecimal.ZERO, BigDecimal::add));

        var saved = orderRepository.save(order);
        orderEventPublisher.publishCreated(saved);
        return toResponse(saved);
    }

    @Transactional(readOnly = true)
    public OrderResponse get(UUID orderId) {
        return toResponse(findOrder(orderId));
    }

    @Transactional
    public void handlePaymentProcessed(UUID orderId) {
        var order = findOrder(orderId);
        if (order.getStatus() != OrderStatus.PENDING) {
            return;
        }
        order.setStatus(OrderStatus.PAYMENT_CONFIRMED);
        order.touch();
        inventoryEventPublisher.publishReserveRequested(orderRepository.save(order));
    }

    @Transactional
    public void handlePaymentFailed(UUID orderId, String reason) {
        var order = findOrder(orderId);
        if (order.getStatus() == OrderStatus.CANCELLED || order.getStatus() == OrderStatus.COMPLETED) {
            return;
        }
        order.setStatus(OrderStatus.CANCELLED);
        order.setFailureReason(reason);
        order.touch();
        orderEventPublisher.publishCancelled(orderRepository.save(order));
    }

    @Transactional
    public void handleInventoryReserved(UUID orderId) {
        var order = findOrder(orderId);
        if (order.getStatus() != OrderStatus.PAYMENT_CONFIRMED) {
            return;
        }
        order.setStatus(OrderStatus.COMPLETED);
        order.touch();
        orderEventPublisher.publishCompleted(orderRepository.save(order));
    }

    @Transactional
    public void handleInventoryReservationFailed(UUID orderId, String reason) {
        var order = findOrder(orderId);
        if (order.getStatus() == OrderStatus.CANCELLED || order.getStatus() == OrderStatus.COMPLETED) {
            return;
        }
        order.setStatus(OrderStatus.CANCELLED);
        order.setFailureReason(reason == null ? "Inventory reservation failed" : reason);
        order.touch();
        var savedOrder = orderRepository.save(order);
        paymentEventPublisher.publishRefundRequested(savedOrder);
        orderEventPublisher.publishCancelled(savedOrder);
    }

    private OrderEntity findOrder(UUID orderId) {
        return orderRepository.findById(orderId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Order not found"));
    }

    private OrderLine toLine(OrderItemRequest item) {
        var line = new OrderLine();
        line.setProductId(item.productId());
        line.setQuantity(item.quantity());
        line.setUnitPrice(item.unitPrice());
        return line;
    }

    private OrderResponse toResponse(OrderEntity order) {
        return new OrderResponse(
                order.getId(),
                order.getUserId(),
                order.getTotalAmount(),
                order.getStatus(),
                order.getFailureReason(),
                order.getCreatedAt(),
                order.getUpdatedAt(),
                order.getItems().stream()
                        .map(item -> new OrderItemRequest(item.getProductId(), item.getQuantity(), item.getUnitPrice()))
                        .toList()
        );
    }
}
