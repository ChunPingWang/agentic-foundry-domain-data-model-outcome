package com.example.sales.inventory.application;

import com.example.sales.inventory.domain.StockItem;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class InventoryService implements InventoryPort {

    private final StockRepositoryPort stockRepository;

    public InventoryService(StockRepositoryPort stockRepository) {
        this.stockRepository = stockRepository;
    }

    @Override
    @Transactional(readOnly = true)
    public int currentQuantity(String productName) {
        return stockRepository.findByProductName(productName)
                .map(StockItem::getQuantity)
                .orElseThrow(() -> new ProductNotFoundException(productName));
    }

    @Override
    @Transactional(readOnly = true)
    public boolean hasStock(String productName) {
        return stockRepository.findByProductName(productName)
                .map(s -> s.getQuantity() > 0)
                .orElse(false);
    }

    @Override
    @Transactional
    public void deduct(String productName, int quantity) {
        StockItem item = stockRepository.findByProductName(productName)
                .orElseThrow(() -> new ProductNotFoundException(productName));
        item.deduct(quantity);
        stockRepository.save(item);
    }

    @Override
    @Transactional
    public void increment(String productName, int quantity) {
        StockItem item = stockRepository.findByProductName(productName)
                .orElseGet(() -> new StockItem(productName, 0));
        item.increment(quantity);
        stockRepository.save(item);
    }
}