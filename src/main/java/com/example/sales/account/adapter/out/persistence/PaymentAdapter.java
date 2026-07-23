package com.example.sales.account.adapter.out.persistence;

import com.example.sales.account.application.PaymentDeclinedException;
import com.example.sales.account.application.PaymentPort;
import com.example.sales.account.domain.Money;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

/**
 * Credit-card payment adapter. Uses a persisted authorization record so that
 * pre-auth / charge / release state transitions are durable.
 *
 * A card id prefixed with "DECLINE" simulates a gateway decline (deterministic tests).
 */
@Component
public class PaymentAdapter implements PaymentPort {

    private final PaymentJpaRepository repository;

    public PaymentAdapter(PaymentJpaRepository repository) {
        this.repository = repository;
    }

    @Override
    @Transactional
    public String preAuthorise(String cardId, Money amount) {
        if (cardId != null && cardId.startsWith("DECLINE")) {
            throw new PaymentDeclinedException("Pre-authorisation declined for card " + cardId);
        }
        String authId = UUID.randomUUID().toString();
        repository.save(new PaymentEntity(authId, cardId, amount.amount(), "PRE_AUTH"));
        return authId;
    }

    @Override
    @Transactional
    public void charge(String authId) {
        PaymentEntity entity = repository.findById(authId)
                .orElseThrow(() -> new PaymentDeclinedException("Unknown authorization: " + authId));
        if ("FAIL_CHARGE".equals(entity.getStatus())) {
            throw new PaymentDeclinedException("Charge declined for authorization " + authId);
        }
        entity.setStatus("CHARGED");
        repository.save(entity);
    }

    @Override
    @Transactional
    public void release(String authId) {
        repository.findById(authId).ifPresent(entity -> {
            entity.setStatus("RELEASED");
            repository.save(entity);
        });
    }

    @Override
    @Transactional
    public void refund(String cardId, Money amount) {
        if (cardId != null && cardId.startsWith("REFUND_FAIL")) {
            throw new PaymentDeclinedException("Refund failed for card " + cardId);
        }
        String refundId = "REFUND-" + UUID.randomUUID();
        repository.save(new PaymentEntity(refundId, cardId, amount.amount(), "REFUNDED"));
    }
}