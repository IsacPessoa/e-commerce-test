package br.com.ecommerce.backend.client;

import br.com.ecommerce.backend.entity.PaymentStatus;

import java.math.BigDecimal;

public interface PaymentGateway {

    Charge charge(BigDecimal amount, String cardNumber);

    String refund(String transactionId, BigDecimal amount);

    record Charge(PaymentStatus status, String transactionId, String declineReason) {
    }
}
