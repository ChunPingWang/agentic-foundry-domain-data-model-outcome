package com.example.sales.sales.adapter.in.web;

import com.example.sales.inventory.application.ProductNotFoundException;
import com.example.sales.sales.application.SalesUseCase;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/sales")
public class SalesController {

    private final SalesUseCase salesUseCase;

    public SalesController(SalesUseCase salesUseCase) {
        this.salesUseCase = salesUseCase;
    }

    @GetMapping("/stock")
    public ResponseEntity<StockResponse> queryStock(@RequestParam("product") String product) {
        if (product == null || product.isBlank()) {
            return ResponseEntity.badRequest().build();
        }
        int qty = salesUseCase.queryStock(product);
        return ResponseEntity.ok(new StockResponse(product, qty));
    }

    @PostMapping("/purchase")
    public ResponseEntity<OutcomeResponse> purchase(@RequestBody PurchaseRequest request) {
        var result = salesUseCase.purchase(request.product(), request.quantity(), request.cardId());
        OutcomeResponse body = new OutcomeResponse(result.success(), result.message());
        return result.success()
                ? ResponseEntity.ok(body)
                : ResponseEntity.unprocessableEntity().body(body);
    }

    @PostMapping("/return")
    public ResponseEntity<OutcomeResponse> returnProduct(@RequestBody ReturnRequest request) {
        var result = salesUseCase.returnProduct(request.product(), request.quantity(), request.cardId());
        OutcomeResponse body = new OutcomeResponse(result.success(), result.message());
        return result.success()
                ? ResponseEntity.ok(body)
                : ResponseEntity.unprocessableEntity().body(body);
    }

    @ExceptionHandler(ProductNotFoundException.class)
    public ResponseEntity<OutcomeResponse> handleNotFound(ProductNotFoundException ex) {
        return ResponseEntity.status(HttpStatus.NOT_FOUND)
                .body(new OutcomeResponse(false, ex.getMessage()));
    }

    @ExceptionHandler(IllegalArgumentException.class)
    public ResponseEntity<OutcomeResponse> handleBadRequest(IllegalArgumentException ex) {
        return ResponseEntity.badRequest().body(new OutcomeResponse(false, ex.getMessage()));
    }

    public record StockResponse(String product, int quantity) {
    }

    public record PurchaseRequest(String product, int quantity, String cardId) {
    }

    public record ReturnRequest(String product, int quantity, String cardId) {
    }

    public record OutcomeResponse(boolean success, String message) {
    }
}