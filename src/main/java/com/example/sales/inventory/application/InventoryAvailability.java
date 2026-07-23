package com.example.sales.inventory.application;

/**
 * Small collaborator providing the BR-03 "at least" availability check without
 * modifying the core InventoryPort. Injected into the SAGA orchestrator.
 */
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

@Component
public class InventoryAvailability {

    private final StockRepositoryPort stockRepository;

    public InventoryAvailability(StockRepositoryPort stockRepository) {
        this.stockRepository = stockRepository;
    }

    @Transactional(readOnly = true)
    public boolean currentQuantityAtLeast(String productName, int quantity) {
        return stockRepository.findByProductName(productName)
                .map(s -> s.hasAtLeast(quantity))
                .orElse(false);
    }
}