package br.com.ecommerce.backend.client;

import br.com.ecommerce.backend.entity.PaymentStatus;

import java.math.BigDecimal;

public interface PaymentGateway {

    Charge charge(BigDecimal amount, String cardNumber);

    record Charge(PaymentStatus status, String transactionId, String declineReason) {
    }
}
