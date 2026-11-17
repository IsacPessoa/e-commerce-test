package br.com.ecommerce.backend.controller;

import br.com.ecommerce.backend.dto.AddCartItemRequest;
import br.com.ecommerce.backend.dto.ApplyCouponRequest;
import br.com.ecommerce.backend.dto.CartItemResponse;
import br.com.ecommerce.backend.dto.CartResponse;
import br.com.ecommerce.backend.dto.UpdateCartItemRequest;
import br.com.ecommerce.backend.entity.Cart;
import br.com.ecommerce.backend.entity.ProductVariation;
import br.com.ecommerce.backend.entity.User;
import br.com.ecommerce.backend.service.CartService;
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

    @GetMapping
    public CartResponse getCart(@AuthenticationPrincipal User user) {
        return toResponse(cartService.getCart(user));
    }

    @PostMapping("/items")
    public CartResponse addItem(@AuthenticationPrincipal User user,
                                @Valid @RequestBody AddCartItemRequest request) {
        return toResponse(cartService.addItem(user, request.productVariationId(), request.quantity()));
    }

    @PatchMapping("/items/{itemId}")
    public CartResponse updateItem(@AuthenticationPrincipal User user,
                                   @PathVariable Long itemId,
                                   @Valid @RequestBody UpdateCartItemRequest request) {
        return toResponse(cartService.updateItemQuantity(user, itemId, request.quantity()));
    }

    @DeleteMapping("/items/{itemId}")
    public CartResponse removeItem(@AuthenticationPrincipal User user, @PathVariable Long itemId) {
        return toResponse(cartService.removeItem(user, itemId));
    }

    @DeleteMapping
    public CartResponse clear(@AuthenticationPrincipal User user) {
        return toResponse(cartService.clear(user));
    }

    @PostMapping("/coupon")
    public CartResponse applyCoupon(@AuthenticationPrincipal User user,
                                    @Valid @RequestBody ApplyCouponRequest request) {
        return toResponse(cartService.applyCoupon(user, request.code()));
    }

    @DeleteMapping("/coupon")
    public CartResponse removeCoupon(@AuthenticationPrincipal User user) {
        return toResponse(cartService.removeCoupon(user));
    }

    private CartResponse toResponse(Cart cart) {
        List<CartItemResponse> items = cart.getItems().stream()
                .map(item -> {
                    ProductVariation variation = item.getProductVariation();
                    BigDecimal subtotal = variation.getPrice().multiply(BigDecimal.valueOf(item.getQuantity()));

                    return new CartItemResponse(
                            item.getId(),
                            variation.getId(),
                            variation.getProduct().getName(),
                            variation.getSku(),
                            variation.getSize(),
                            variation.getColor(),
                            variation.getPrice(),
                            item.getQuantity(),
                            subtotal);
                })
                .toList();

        BigDecimal subtotal = cart.calculateSubtotal();
        BigDecimal discount = cart.calculateDiscount();
        String couponCode = cart.getCoupon() == null ? null : cart.getCoupon().getCode();

        return new CartResponse(cart.getId(), items, subtotal, discount, subtotal.subtract(discount), couponCode);
    }
}
