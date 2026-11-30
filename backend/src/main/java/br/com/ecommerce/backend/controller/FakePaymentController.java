package br.com.ecommerce.backend.controller;

import br.com.ecommerce.backend.exception.ResourceNotFoundException;
import br.com.ecommerce.backend.service.PaymentEvents;
import lombok.RequiredArgsConstructor;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

/**
 * Stands in for the provider's webhook when the simulated provider is on: "the customer paid this Pix".
 * It only exists with {@code app.payment.provider=fake}; with Stripe the route is not even registered.
 */
@RestController
@RequestMapping("/api/payments/fake")
@RequiredArgsConstructor
@ConditionalOnProperty(name = "app.payment.provider", havingValue = "fake", matchIfMissing = true)
public class FakePaymentController {

    private final PaymentEvents paymentEvents;

    @PostMapping("/{reference}/pay")
    public ResponseEntity<Void> pay(@PathVariable String reference) {
        var notice = new PaymentEvents.Notice("fake_evt_" + UUID.randomUUID(), "FAKE", "fake.payment.succeeded",
                PaymentEvents.Type.SUCCEEDED, reference, null, null);
        if (paymentEvents.handle(notice) == PaymentEvents.Result.UNKNOWN_PAYMENT) {
            throw new ResourceNotFoundException("Payment not found");
        }
        return ResponseEntity.noContent().build();
    }
}
