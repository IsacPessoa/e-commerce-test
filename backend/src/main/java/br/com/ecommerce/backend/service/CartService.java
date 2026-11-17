package br.com.ecommerce.backend.service;

import br.com.ecommerce.backend.entity.Cart;
import br.com.ecommerce.backend.entity.CartItem;
import br.com.ecommerce.backend.entity.Coupon;
import br.com.ecommerce.backend.entity.ProductVariation;
import br.com.ecommerce.backend.entity.User;
import br.com.ecommerce.backend.exception.InsufficientStockException;
import br.com.ecommerce.backend.exception.InvalidCouponException;
import br.com.ecommerce.backend.exception.ResourceNotFoundException;
import br.com.ecommerce.backend.repository.CartRepository;
import br.com.ecommerce.backend.repository.CouponRepository;
import br.com.ecommerce.backend.repository.ProductVariationRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;

@Service
@RequiredArgsConstructor
public class CartService {

    private final CartRepository cartRepository;
    private final ProductVariationRepository productVariationRepository;
    private final CouponRepository couponRepository;

    @Transactional
    public Cart getCart(User user) {
        Cart cart = getOrCreateCart(user);
        dropCouponIfInvalid(cart);
        return cart;
    }

    @Transactional
    public Cart addItem(User user, Long productVariationId, int quantity) {
        ProductVariation variation = productVariationRepository.findById(productVariationId)
                .filter(v -> Boolean.TRUE.equals(v.getActive()))
                .filter(v -> Boolean.TRUE.equals(v.getProduct().getActive()))
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Product variation not found with id: " + productVariationId));

        Cart cart = getOrCreateCart(user);

        CartItem existing = cart.getItems().stream()
                .filter(i -> i.getProductVariation().getId().equals(productVariationId))
                .findFirst()
                .orElse(null);

        int newQuantity = (existing == null ? 0 : existing.getQuantity()) + quantity;
        validateStock(variation, newQuantity);

        if (existing == null) {
            CartItem item = new CartItem();
            item.setProductVariation(variation);
            item.setQuantity(newQuantity);
            item.setCreatedAt(LocalDateTime.now());
            cart.addItem(item);
        } else {
            existing.setQuantity(newQuantity);
        }

        return save(cart);
    }

    @Transactional
    public Cart updateItemQuantity(User user, Long itemId, int quantity) {
        Cart cart = getOrCreateCart(user);
        CartItem item = findItem(cart, itemId);

        validateStock(item.getProductVariation(), quantity);
        item.setQuantity(quantity);

        return save(cart);
    }

    @Transactional
    public Cart removeItem(User user, Long itemId) {
        Cart cart = getOrCreateCart(user);
        CartItem item = findItem(cart, itemId);

        cart.getItems().remove(item);

        return save(cart);
    }

    @Transactional
    public Cart clear(User user) {
        Cart cart = getOrCreateCart(user);

        cart.getItems().clear();

        return save(cart);
    }

    @Transactional
    public Cart applyCoupon(User user, String code) {
        String normalizedCode = code.trim().toUpperCase();

        Coupon coupon = couponRepository.findByCode(normalizedCode)
                .orElseThrow(() -> new ResourceNotFoundException("Coupon not found: " + normalizedCode));

        Cart cart = getOrCreateCart(user);

        coupon.validationError(cart.calculateSubtotal())
                .ifPresent(reason -> {
                    throw new InvalidCouponException(reason);
                });

        cart.setCoupon(coupon);

        return save(cart);
    }

    @Transactional
    public Cart removeCoupon(User user) {
        Cart cart = getOrCreateCart(user);

        cart.setCoupon(null);

        return save(cart);
    }

    private Cart save(Cart cart) {
        dropCouponIfInvalid(cart);
        cart.setUpdatedAt(LocalDateTime.now());
        return cartRepository.save(cart);
    }

    private void dropCouponIfInvalid(Cart cart) {
        if (cart.getCoupon() != null
                && cart.getCoupon().validationError(cart.calculateSubtotal()).isPresent()) {
            cart.setCoupon(null);
        }
    }

    private Cart getOrCreateCart(User user) {
        return cartRepository.findByUser(user).orElseGet(() -> {
            Cart cart = new Cart();
            cart.setUser(user);
            cart.setCreatedAt(LocalDateTime.now());
            cart.setUpdatedAt(LocalDateTime.now());
            return cartRepository.save(cart);
        });
    }

    private CartItem findItem(Cart cart, Long itemId) {
        return cart.getItems().stream()
                .filter(i -> i.getId().equals(itemId))
                .findFirst()
                .orElseThrow(() -> new ResourceNotFoundException("Cart item not found with id: " + itemId));
    }

    private void validateStock(ProductVariation variation, int requestedQuantity) {
        if (requestedQuantity > variation.getStockQuantity()) {
            throw new InsufficientStockException(
                    "Insufficient stock for SKU " + variation.getSku()
                            + ": requested " + requestedQuantity
                            + ", available " + variation.getStockQuantity());
        }
    }
}
