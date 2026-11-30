package br.com.ecommerce.backend.controller;

import br.com.ecommerce.backend.dto.AddCartItemRequest;
import br.com.ecommerce.backend.dto.ApplyCouponRequest;
import br.com.ecommerce.backend.dto.CartItemResponse;
import br.com.ecommerce.backend.dto.CartResponse;
import br.com.ecommerce.backend.dto.UpdateCartItemRequest;
import br.com.ecommerce.backend.entity.Cart;
import br.com.ecommerce.backend.entity.User;
import br.com.ecommerce.backend.security.GuestTokens;
import br.com.ecommerce.backend.security.ClientIp;
import br.com.ecommerce.backend.security.RateLimits;
import br.com.ecommerce.backend.service.CartOwner;
import jakarta.servlet.http.HttpServletRequest;
import br.com.ecommerce.backend.service.CartService;
import br.com.ecommerce.backend.service.Pricing;
import br.com.ecommerce.backend.service.PricingService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.util.List;

@RestController
@RequestMapping("/api/cart")
@RequiredArgsConstructor
public class CartController {

    private final CartService cartService;
    private final PricingService pricingService;
    private final RateLimits limits;
    private final ClientIp clientIp;

    @GetMapping
    public CartResponse getCart(CartOwner owner) {
        return toResponse(cartService.getCart(owner));
    }

    @PostMapping("/items")
    public CartResponse addItem(CartOwner owner,
                                @Valid @RequestBody AddCartItemRequest request, HttpServletRequest http) {
        if (!owner.isUser()) {
            limits.guestCart(clientIp.of(http));
        }
        return toResponse(cartService.addItem(owner, request.productVariationId(), request.quantity()));
    }

    @PatchMapping("/items/{itemId}")
    public CartResponse updateItem(CartOwner owner,
                                   @PathVariable Long itemId,
                                   @Valid @RequestBody UpdateCartItemRequest request) {
        return toResponse(cartService.updateItemQuantity(owner, itemId, request.quantity()));
    }

    @DeleteMapping("/items/{itemId}")
    public CartResponse removeItem(CartOwner owner, @PathVariable Long itemId) {
        return toResponse(cartService.removeItem(owner, itemId));
    }

    @DeleteMapping
    public CartResponse clear(CartOwner owner) {
        return toResponse(cartService.clear(owner));
    }

    /** Logged-in only (see SecurityConfig): moves the guest cart of this browser into the account's cart. */
    @PostMapping("/merge")
    public CartResponse merge(@AuthenticationPrincipal User user,
                              @RequestHeader(GuestTokens.HEADER) String guestToken) {
        return toResponse(cartService.mergeGuestCart(user, guestToken));
    }

    @PostMapping("/coupon")
    public CartResponse applyCoupon(CartOwner owner,
                                    @Valid @RequestBody ApplyCouponRequest request) {
        return toResponse(cartService.applyCoupon(owner, request.code()));
    }

    @DeleteMapping("/coupon")
    public CartResponse removeCoupon(CartOwner owner) {
        return toResponse(cartService.removeCoupon(owner));
    }

    private CartResponse toResponse(Cart cart) {
        Pricing pricing = pricingService.current();
        List<CartItemResponse> items = cart.getItems().stream()
                .map(i -> CartItemResponse.from(i, pricing))
                .toList();

        BigDecimal subtotal = cart.calculateSubtotal(pricing);
        BigDecimal discount = cart.calculateDiscount(pricing);
        String couponCode = cart.getCoupon() == null ? null : cart.getCoupon().getCode();

        return new CartResponse(cart.getId(), items, subtotal, discount, subtotal.subtract(discount), couponCode);
    }
}
