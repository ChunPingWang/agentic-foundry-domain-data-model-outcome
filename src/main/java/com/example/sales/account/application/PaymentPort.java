package com.example.sales.account.application;

import com.example.sales.account.domain.Money;

/**
 * Out-port for credit-card payment operations (BR-08 credit card only).
 */
public interface PaymentPort {

    /** Pre-authorise (reserve) the full amount. Returns an authorization id. */
    String preAuthorise(String cardId, Money amount);

    /** Capture / charge a prior pre-authorisation (BR-04). */
    void charge(String authId);

    /** Release a pre-authorisation without charging (SAGA compensation, BR-05). */
    void release(String authId);

    /** Refund a charged amount (return flow, US-04). */
    void refund(String cardId, Money amount);
}