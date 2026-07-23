package com.example.sales.sales.application;

/**
 * In-port describing the Sales use cases (enquiry, purchase, return).
 */
public interface SalesUseCase {

    int queryStock(String productName);

    PurchaseResult purchase(String productName, int quantity, String cardId);

    ReturnResult returnProduct(String productName, int quantity, String cardId);

    record PurchaseResult(boolean success, String message) {
        public static PurchaseResult ok() {
            return new PurchaseResult(true, "Purchase complete");
        }
        public static PurchaseResult fail(String reason) {
            return new PurchaseResult(false, reason);
        }
    }

    record ReturnResult(boolean success, String message) {
        public static ReturnResult ok() {
            return new ReturnResult(true, "Return complete");
        }
        public static ReturnResult fail(String reason) {
            return new ReturnResult(false, reason);
        }
    }
}