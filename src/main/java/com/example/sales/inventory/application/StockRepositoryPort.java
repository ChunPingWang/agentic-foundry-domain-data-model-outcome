package com.example.sales.inventory.application;

import com.example.sales.inventory.domain.StockItem;

import java.util.Optional;

public interface StockRepositoryPort {
    Optional<StockItem> findByProductName(String productName);
    StockItem save(StockItem item);
}