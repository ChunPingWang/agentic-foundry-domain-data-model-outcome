package com.example.sales.inventory.adapter.in.web;

import com.example.sales.inventory.application.InventoryPort;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/inventory")
public class InventoryController {

    private final InventoryPort inventoryPort;

    public InventoryController(InventoryPort inventoryPort) {
        this.inventoryPort = inventoryPort;
    }

    @GetMapping("/stock")
    public int stock(@RequestParam("product") String product) {
        return inventoryPort.currentQuantity(product);
    }

    @PostMapping("/increment")
    public void increment(@RequestParam("product") String product,
                          @RequestParam("quantity") int quantity) {
        inventoryPort.increment(product, quantity);
    }
}