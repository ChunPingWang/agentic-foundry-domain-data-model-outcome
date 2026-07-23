package com.example.sales.inventory.adapter.out.persistence;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface StockItemJpaRepository extends JpaRepository<StockItemEntity, String> {
    Optional<StockItemEntity> findByProductName(String productName);
}