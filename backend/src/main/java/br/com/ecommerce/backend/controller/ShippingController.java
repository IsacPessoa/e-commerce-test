package br.com.ecommerce.backend.controller;

import br.com.ecommerce.backend.dto.ShippingEstimateResponse;
import br.com.ecommerce.backend.dto.ShippingQuoteResponse;
import br.com.ecommerce.backend.entity.User;
import br.com.ecommerce.backend.service.ShippingService;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.math.BigDecimal;

@RestController
@RequestMapping("/api/shipping")
@RequiredArgsConstructor
public class ShippingController {

    private final ShippingService shippingService;

    @GetMapping("/estimate")
    public ShippingEstimateResponse estimate(@RequestParam String cep, @RequestParam BigDecimal orderValue) {
        return shippingService.estimate(cep, orderValue);
    }

    @GetMapping("/by-state")
    public ShippingEstimateResponse byState(@RequestParam String state, @RequestParam BigDecimal orderValue) {
        return shippingService.estimateForState(state, orderValue);
    }

    @GetMapping("/options")
    public ShippingQuoteResponse options(@AuthenticationPrincipal User user,
                                         @RequestParam Long addressId) {
        return shippingService.quote(user, addressId);
    }
}
