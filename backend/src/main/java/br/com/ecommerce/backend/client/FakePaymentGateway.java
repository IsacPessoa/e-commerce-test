package br.com.ecommerce.backend.client;

import br.com.ecommerce.backend.dto.PaymentRequest;
import br.com.ecommerce.backend.entity.PaymentMethod;
import br.com.ecommerce.backend.exception.InvalidPaymentException;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.time.YearMonth;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * A payment provider that exists only on this machine. It is what makes the shop usable (and testable) with no
 * account anywhere. The card path answers at once, like the old synchronous checkout; Pix stays pending until
 * something confirms it through {@code POST /api/payments/fake/{reference}/pay}, which stands in for the webhook.
 */
@Component
@ConditionalOnProperty(name = "app.payment.provider", havingValue = "fake", matchIfMissing = true)
public class FakePaymentGateway implements PaymentGateway {

    private static final Map<String, String> DECLINED_TEST_CARDS = Map.of(
            "4000000000000002", "Card declined",
            "4000000000009995", "Insufficient funds",
            "4000000000000069", "Expired card"
    );

    @Override
    public String name() {
        return "FAKE";
    }

    @Override
    public Set<PaymentMethod> methods() {
        return Set.of(PaymentMethod.CARD, PaymentMethod.PIX);
    }

    @Override
    public Intent create(NewPayment payment) {
        if (payment.amount() == null || payment.amount().signum() <= 0) {
            throw new InvalidPaymentException("Payment amount must be greater than zero");
        }
        return payment.method() == PaymentMethod.PIX ? createPix(payment) : charge(payment.card());
    }

    private Intent createPix(NewPayment payment) {
        String reference = "fake_pix_" + UUID.randomUUID();
        // Looks like a BR Code ("Pix copia e cola") but it is not payable anywhere.
        String code = "00020126580014br.gov.bcb.pix0136" + reference + "5204000053039865406"
                + payment.amount().setScale(2).toPlainString().replace(".", "")
                + "5802BR5906ATELIE6009SAO PAULO62070503***6304FAKE";
        return new Intent(reference, Outcome.PENDING, null, code, null, null);
    }

    private Intent charge(PaymentRequest card) {
        if (card == null || card.cardNumber() == null || card.expiry() == null) {
            throw new InvalidPaymentException("Card details are required");
        }
        String number = card.cardNumber().replace(" ", "");

        if (!number.matches("\\d{13,19}") || !passesLuhn(number)) {
            throw new InvalidPaymentException("Invalid card number");
        }
        if (isExpired(card.expiry())) {
            throw new InvalidPaymentException("Card has expired");
        }

        String reference = "fake_" + UUID.randomUUID();
        String declineReason = DECLINED_TEST_CARDS.get(number);
        if (declineReason != null) {
            return new Intent(reference, Outcome.DECLINED, null, null, declineReason, null);
        }
        return new Intent(reference, Outcome.SUCCEEDED, null, null, null,
                new CardDetails(detectBrand(number), number.substring(number.length() - 4)));
    }

    @Override
    public CardDetails cardDetails(String reference) {
        return null;
    }

    @Override
    public void cancel(String reference) {
        // Nothing exists outside this process.
    }

    @Override
    public String refund(String reference, BigDecimal amount) {
        if (reference == null || reference.isBlank() || amount == null || amount.signum() <= 0) {
            throw new InvalidPaymentException("A refund needs a payment and a positive amount");
        }
        return "fake_refund_" + UUID.randomUUID();
    }

    private static boolean passesLuhn(String number) {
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

    private static boolean isExpired(String expiry) {
        int month = Integer.parseInt(expiry.substring(0, 2));
        int year = 2000 + Integer.parseInt(expiry.substring(3, 5));
        return YearMonth.now().isAfter(YearMonth.of(year, month));
    }

    private static String detectBrand(String number) {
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
