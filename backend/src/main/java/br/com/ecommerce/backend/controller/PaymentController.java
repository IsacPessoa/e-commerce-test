package br.com.ecommerce.backend.controller;

import br.com.ecommerce.backend.entity.PaymentMethod;
import br.com.ecommerce.backend.service.PaymentService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/payments")
@RequiredArgsConstructor
public class PaymentController {

    private final PaymentService paymentService;

    /** What the checkout needs to draw its payment step. Public: nothing here is secret. */
    public record PaymentConfig(String provider, List<PaymentMethod> methods, String publishableKey, int expiryMinutes) {
    }

    @GetMapping("/config")
    public PaymentConfig config() {
        List<PaymentMethod> methods = paymentService.methods().stream().sorted().toList();
        return new PaymentConfig(paymentService.provider(), methods, paymentService.publishableKey(),
                paymentService.expiryMinutes());
    }
}
