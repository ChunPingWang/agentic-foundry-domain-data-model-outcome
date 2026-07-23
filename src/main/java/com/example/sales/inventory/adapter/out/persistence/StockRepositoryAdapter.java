package com.example.sales.inventory.adapter.out.persistence;

import com.example.sales.inventory.application.StockRepositoryPort;
import com.example.sales.inventory.domain.StockItem;
import org.springframework.stereotype.Component;

import java.util.Optional;

@Component
public class StockRepositoryAdapter implements StockRepositoryPort {

    private final StockItemJpaRepository jpa;

    public StockRepositoryAdapter(StockItemJpaRepository jpa) {
        this.jpa = jpa;
    }

    @Override
    public Optional<StockItem> findByProductName(String productName) {
        return jpa.findByProductName(productName)
                .map(e -> new StockItem(e.getProductName(), e.getQuantity()));
    }

    @Override
    public StockItem save(StockItem item) {
        StockItemEntity entity = jpa.findByProductName(item.getProductName())
                .orElseGet(() -> new StockItemEntity(item.getProductName(), item.getQuantity()));
        entity.setQuantity(item.getQuantity());
        jpa.save(entity);
        return item;
    }
}