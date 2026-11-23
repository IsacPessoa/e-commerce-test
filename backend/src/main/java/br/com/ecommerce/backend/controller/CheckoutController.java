package br.com.ecommerce.backend.controller;

import br.com.ecommerce.backend.dto.CartItemResponse;
import br.com.ecommerce.backend.dto.CheckoutSummaryResponse;
import br.com.ecommerce.backend.entity.ShippingAddress;
import br.com.ecommerce.backend.entity.ShippingMethod;
import br.com.ecommerce.backend.exception.BadRequestException;
import br.com.ecommerce.backend.service.CartOwner;
import br.com.ecommerce.backend.service.CheckoutService;
import lombok.RequiredArgsConstructor;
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

    /**
     * Logged-in customers send {@code addressId}; visitors only {@code state} (the UF is all the shipping price
     * depends on). Either way the server recomputes everything from the cart.
     */
    @GetMapping("/summary")
    public CheckoutSummaryResponse summary(CartOwner owner,
                                           @RequestParam(required = false) Long addressId,
                                           @RequestParam(required = false) String state,
                                           @RequestParam ShippingMethod shippingMethod) {
        CheckoutService.Checkout checkout;
        if (owner.isUser()) {
            if (addressId == null) {
                throw new BadRequestException("addressId is required");
            }
            checkout = checkoutService.prepareForUser(owner.user(), addressId, shippingMethod);
        } else {
            if (state == null || !state.matches("(?i)^[A-Z]{2}$")) {
                throw new BadRequestException("state is required (e.g. SP)");
            }
            ShippingAddress destination = new ShippingAddress();
            destination.setState(state.toUpperCase());
            checkout = checkoutService.prepareForGuest(owner, destination, shippingMethod);
        }

        List<CartItemResponse> items = checkout.cart().getItems().stream()
                .map(i -> CartItemResponse.from(i, checkout.pricing()))
                .toList();
        String couponCode = checkout.cart().getCoupon() == null ? null : checkout.cart().getCoupon().getCode();

        return new CheckoutSummaryResponse(
                items,
                couponCode,
                checkout.subtotal(),
                checkout.discount(),
                checkout.shipping().method(),
                checkout.shipping().price(),
                checkout.shipping().estimatedDays(),
                checkout.total());
    }
}
