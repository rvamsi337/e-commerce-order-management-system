package com.ecommerce.inventory.repository;

import java.util.UUID;

import com.ecommerce.inventory.entity.InventoryItem;
import org.springframework.data.jpa.repository.JpaRepository;

public interface InventoryRepository extends JpaRepository<InventoryItem, UUID> {
}
