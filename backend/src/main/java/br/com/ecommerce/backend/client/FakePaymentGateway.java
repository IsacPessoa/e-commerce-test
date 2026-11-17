package br.com.ecommerce.backend.client;

import br.com.ecommerce.backend.entity.PaymentStatus;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.util.Map;
import java.util.UUID;

@Component
public class FakePaymentGateway implements PaymentGateway {

    private static final Map<String, String> DECLINED_TEST_CARDS = Map.of(
            "4000000000000002", "Card declined",
            "4000000000009995", "Insufficient funds",
            "4000000000000069", "Expired card"
    );

    @Override
    public Charge charge(BigDecimal amount, String cardNumber) {
        String transactionId = "fake_" + UUID.randomUUID();

        String declineReason = DECLINED_TEST_CARDS.get(cardNumber);
        if (declineReason != null) {
            return new Charge(PaymentStatus.DECLINED, transactionId, declineReason);
        }

        return new Charge(PaymentStatus.APPROVED, transactionId, null);
    }

    @Override
    public String refund(String transactionId, BigDecimal amount) {
        return "fake_refund_" + UUID.randomUUID();
    }
}
