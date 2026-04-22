package com.ecommerce.order.entity;

import java.math.BigDecimal;
import java.util.UUID;

import jakarta.persistence.Embeddable;

@Embeddable
public class OrderLine {
    private UUID productId;
    private Integer quantity;
    private BigDecimal unitPrice;

    public UUID getProductId() {
        return productId;
    }

    public void setProductId(UUID productId) {
        this.productId = productId;
    }

    public Integer getQuantity() {
        return quantity;
    }

    public void setQuantity(Integer quantity) {
        this.quantity = quantity;
    }

    public BigDecimal getUnitPrice() {
        return unitPrice;
    }

    public void setUnitPrice(BigDecimal unitPrice) {
        this.unitPrice = unitPrice;
    }
}
