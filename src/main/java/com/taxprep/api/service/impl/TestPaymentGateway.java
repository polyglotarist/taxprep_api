package com.taxprep.api.service.impl;

import com.taxprep.api.enums.TestCard;
import com.taxprep.api.exception.BusinessRuleException;
import com.taxprep.api.service.PaymentGateway;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;

/** Pretend payments for the local and demo profiles. Without it (production) online payment is simply not offered. */
@Service
@ConditionalOnProperty(name = "app.payments.test-mode", havingValue = "true")
public class TestPaymentGateway implements PaymentGateway {

    @Override
    public String charge(BigDecimal amount, TestCard card) {
        if (!card.approved()) {
            throw new BusinessRuleException("The card was declined. Nothing was charged; try another card");
        }
        return card.last4();
    }
}
