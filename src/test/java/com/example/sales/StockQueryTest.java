package com.example.sales;

import com.example.sales.inventory.application.InventoryPort;
import com.example.sales.inventory.application.ProductNotFoundException;
import com.example.sales.sales.application.SalesUseCase;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

@SpringBootTest
class StockQueryTest extends AbstractPostgresTest {

    @Autowired
    SalesUseCase salesUseCase;

    @Autowired
    InventoryPort inventoryPort;

    @Test
    void queryStockReturnsInventoryQuantity() {
        inventoryPort.increment("iPhone 17", 50);
        int qty = salesUseCase.queryStock("iPhone 17");
        assertEquals(50, qty);
    }

    @Test
    void queryUnknownProductThrows() {
        assertThrows(ProductNotFoundException.class,
                () -> salesUseCase.queryStock("Unknown-Product-XYZ"));
    }
}