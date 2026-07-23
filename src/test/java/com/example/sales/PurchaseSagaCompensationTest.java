package com.example.sales;

import com.example.sales.inventory.application.InventoryPort;
import com.example.sales.sales.application.SalesUseCase;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

@SpringBootTest
class PurchaseSagaCompensationTest extends AbstractPostgresTest {

    @Autowired
    SalesUseCase salesUseCase;

    @Autowired
    InventoryPort inventoryPort;

    @Test
    void preAuthFailureLeavesStockUntouched() {
        inventoryPort.increment("PreauthFailProduct", 8);

        // Card prefixed DECLINE => pre-auth throws; stock never deducted (BR-06).
        SalesUseCase.PurchaseResult result =
                salesUseCase.purchase("PreauthFailProduct", 2, "DECLINE-CARD");

        assertFalse(result.success());
        assertEquals(8, inventoryPort.currentQuantity("PreauthFailProduct"));
    }

    @Test
    void insufficientStockReleasesReservationAndDoesNotDeduct() {
        inventoryPort.increment("InsufficientProduct", 1);

        SalesUseCase.PurchaseResult result =
                salesUseCase.purchase("InsufficientProduct", 5, "CARD-OK");

        assertFalse(result.success());
        // stock gate blocks deduction; stock restored/unchanged (BR-03, BR-05)
        assertEquals(1, inventoryPort.currentQuantity("InsufficientProduct"));
    }
}