package br.com.ecommerce.backend.dto;

import br.com.ecommerce.backend.entity.PaymentStatus;

import java.math.BigDecimal;

public record PaymentResult(
        PaymentStatus status,
        String transactionId,
        String cardBrand,
        String cardLast4,
        BigDecimal amount,
        String declineReason
) {
}
