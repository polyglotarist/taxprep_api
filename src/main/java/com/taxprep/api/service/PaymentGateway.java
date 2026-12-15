package com.taxprep.api.service;

import com.taxprep.api.enums.TestCard;

import java.math.BigDecimal;

/**
 * Charges a card for an online payment. The only implementation is the test one, which moves no money.
 * A real provider would go behind this interface with its own hosted card form, so card numbers never reach TaxPrep.
 */
public interface PaymentGateway {

    /** Returns the reference to store with the payment (the card's last 4 digits), or throws 409 if declined. */
    String charge(BigDecimal amount, TestCard card);
}
