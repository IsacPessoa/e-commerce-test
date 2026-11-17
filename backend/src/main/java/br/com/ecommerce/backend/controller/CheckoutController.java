package br.com.ecommerce.backend.controller;

import br.com.ecommerce.backend.dto.AddressResponse;
import br.com.ecommerce.backend.dto.CartItemResponse;
import br.com.ecommerce.backend.dto.CheckoutSummaryResponse;
import br.com.ecommerce.backend.entity.ShippingMethod;
import br.com.ecommerce.backend.entity.User;
import br.com.ecommerce.backend.service.CheckoutService;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/checkout")
@RequiredArgsConstructor
public class CheckoutController {

    private final CheckoutService checkoutService;

    @GetMapping("/summary")
    public CheckoutSummaryResponse summary(@AuthenticationPrincipal User user,
                                           @RequestParam Long addressId,
                                           @RequestParam ShippingMethod shippingMethod) {
        CheckoutService.Checkout checkout = checkoutService.prepare(user, addressId, shippingMethod);

        List<CartItemResponse> items = checkout.cart().getItems().stream()
                .map(CartItemResponse::from)
                .toList();

        String couponCode = checkout.cart().getCoupon() == null ? null : checkout.cart().getCoupon().getCode();

        return new CheckoutSummaryResponse(
                items,
                AddressResponse.from(checkout.address()),
                couponCode,
                checkout.subtotal(),
                checkout.discount(),
                checkout.shipping().method(),
                checkout.shipping().price(),
                checkout.shipping().estimatedDays(),
                checkout.total());
    }
}
