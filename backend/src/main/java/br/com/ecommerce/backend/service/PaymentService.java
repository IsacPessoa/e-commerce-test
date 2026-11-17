package br.com.ecommerce.backend.service;

import br.com.ecommerce.backend.client.PaymentGateway;
import br.com.ecommerce.backend.dto.PaymentRequest;
import br.com.ecommerce.backend.dto.PaymentResult;
import br.com.ecommerce.backend.exception.InvalidPaymentException;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.time.YearMonth;

@Service
@RequiredArgsConstructor
public class PaymentService {

    private final PaymentGateway paymentGateway;

    public PaymentResult charge(BigDecimal amount, PaymentRequest card) {
        if (amount == null || amount.signum() <= 0) {
            throw new InvalidPaymentException("Payment amount must be greater than zero");
        }

        String cardNumber = card.cardNumber().replace(" ", "");

        if (!cardNumber.matches("\\d{13,19}") || !passesLuhn(cardNumber)) {
            throw new InvalidPaymentException("Invalid card number");
        }
        if (isExpired(card.expiry())) {
            throw new InvalidPaymentException("Card has expired");
        }

        PaymentGateway.Charge charge = paymentGateway.charge(amount, cardNumber);

        return new PaymentResult(
                charge.status(),
                charge.transactionId(),
                detectBrand(cardNumber),
                cardNumber.substring(cardNumber.length() - 4),
                amount,
                charge.declineReason());
    }

    public String refund(String transactionId, BigDecimal amount) {
        if (transactionId == null || transactionId.isBlank() || amount == null || amount.signum() <= 0) {
            throw new InvalidPaymentException("A refund needs a transaction and a positive amount");
        }
        return paymentGateway.refund(transactionId, amount);
    }

    private boolean passesLuhn(String number) {
        int sum = 0;
        boolean doubleDigit = false;

        for (int i = number.length() - 1; i >= 0; i--) {
            int digit = number.charAt(i) - '0';
            if (doubleDigit) {
                digit *= 2;
                if (digit > 9) {
                    digit -= 9;
                }
            }
            sum += digit;
            doubleDigit = !doubleDigit;
        }

        return sum % 10 == 0;
    }

    private boolean isExpired(String expiry) {
        int month = Integer.parseInt(expiry.substring(0, 2));
        int year = 2000 + Integer.parseInt(expiry.substring(3, 5));
        return YearMonth.now().isAfter(YearMonth.of(year, month));
    }

    private String detectBrand(String number) {
        if (number.startsWith("4")) {
            return "VISA";
        }
        if (number.matches("^5[1-5].*")) {
            return "MASTERCARD";
        }
        if (number.matches("^3[47].*")) {
            return "AMEX";
        }
        return "OTHER";
    }
}
