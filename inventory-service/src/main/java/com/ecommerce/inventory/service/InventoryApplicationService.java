package com.ecommerce.inventory.service;

import com.ecommerce.common.events.InventoryEvent;
import com.ecommerce.common.events.OrderEvent;
import com.ecommerce.inventory.entity.InventoryItem;
import com.ecommerce.inventory.event.InventoryEventPublisher;
import com.ecommerce.inventory.repository.InventoryRepository;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class InventoryApplicationService {
    private final InventoryRepository inventoryRepository;
    private final InventoryEventPublisher inventoryEventPublisher;
    private final StringRedisTemplate redisTemplate;

    public InventoryApplicationService(InventoryRepository inventoryRepository,
                                       InventoryEventPublisher inventoryEventPublisher,
                                       StringRedisTemplate redisTemplate) {
        this.inventoryRepository = inventoryRepository;
        this.inventoryEventPublisher = inventoryEventPublisher;
        this.redisTemplate = redisTemplate;
    }

    @Transactional
    public void reserve(InventoryEvent event) {
        for (var itemPayload : event.items()) {
            var inventory = inventoryRepository.findById(itemPayload.productId()).orElseGet(() -> bootstrap(itemPayload.productId()));
            if (inventory.getAvailableQuantity() < itemPayload.quantity()) {
                inventoryEventPublisher.publishFailed(event, "Inventory reservation failed for product " + itemPayload.productId());
                return;
            }
        }

        for (var itemPayload : event.items()) {
            var inventory = inventoryRepository.findById(itemPayload.productId()).orElseThrow();
            inventory.setAvailableQuantity(inventory.getAvailableQuantity() - itemPayload.quantity());
            inventory.touch();
            inventoryRepository.save(inventory);
            redisTemplate.delete("stock:" + itemPayload.productId());
        }

        inventoryEventPublisher.publishReserved(event);
    }

    private InventoryItem bootstrap(java.util.UUID productId) {
        var item = new InventoryItem();
        item.setProductId(productId);
        item.setAvailableQuantity(100);
        return inventoryRepository.save(item);
    }
}
