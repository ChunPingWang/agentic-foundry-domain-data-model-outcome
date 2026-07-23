package com.example.sales.account.adapter.out.persistence;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Version;

import java.math.BigDecimal;

@Entity
@Table(name = "payment_authorization")
public class PaymentEntity {

    @Id
    @Column(name = "auth_id")
    private String authId;

    @Column(name = "card_id", nullable = false)
    private String cardId;

    @Column(name = "amount", nullable = false)
    private BigDecimal amount;

    @Column(name = "status", nullable = false)
    private String status;

    @Version
    @Column(name = "version")
    private Long version;

    protected PaymentEntity() {
    }

    public PaymentEntity(String authId, String cardId, BigDecimal amount, String status) {
        this.authId = authId;
        this.cardId = cardId;
        this.amount = amount;
        this.status = status;
    }

    public String getAuthId() {
        return authId;
    }

    public String getStatus() {
        return status;
    }

    public void setStatus(String status) {
        this.status = status;
    }
}