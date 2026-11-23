package br.com.ecommerce.backend.service;

import br.com.ecommerce.backend.entity.Cart;
import br.com.ecommerce.backend.entity.CartItem;
import br.com.ecommerce.backend.entity.Coupon;
import br.com.ecommerce.backend.entity.ProductVariation;
import br.com.ecommerce.backend.entity.User;
import br.com.ecommerce.backend.exception.BadRequestException;
import br.com.ecommerce.backend.exception.InsufficientStockException;
import br.com.ecommerce.backend.exception.InvalidCouponException;
import br.com.ecommerce.backend.exception.ResourceNotFoundException;
import br.com.ecommerce.backend.repository.CartRepository;
import br.com.ecommerce.backend.repository.CouponRepository;
import br.com.ecommerce.backend.repository.ProductVariationRepository;
import br.com.ecommerce.backend.security.GuestTokens;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.ArrayList;

@Service
@RequiredArgsConstructor
public class CartService {

    /** Different products in one cart. Guest carts are open to anyone, so keep them bounded. */
    static final int MAX_LINES = 30;

    private final CartRepository cartRepository;
    private final ProductVariationRepository productVariationRepository;
    private final CouponRepository couponRepository;
    private final PricingService pricingService;

    /**
     * Reading never creates a guest cart: a visitor who only browses has no row. (A user's cart is created on
     * first access, as it always was.)
     */
    @Transactional
    public Cart getCart(CartOwner owner) {
        Cart cart = owner.isUser() ? getOrCreateUserCart(owner.user())
                : owner.isGuest() ? findGuestCart(owner).orElseGet(Cart::new)
                : new Cart();
        dropCouponIfInvalid(cart, pricingService.current());
        return cart;
    }

    @Transactional
    public Cart addItem(CartOwner owner, Long productVariationId, int quantity) {
        ProductVariation variation = productVariationRepository.findById(productVariationId)
                .filter(this::isOnSale)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Product variation not found with id: " + productVariationId));

        Cart cart = cartForWrite(owner, true);

        CartItem existing = findByVariation(cart, productVariationId);
        int newQuantity = (existing == null ? 0 : existing.getQuantity()) + quantity;
        validateStock(variation, newQuantity);

        if (existing == null) {
            if (cart.getItems().size() >= MAX_LINES) {
                throw new BadRequestException("The cart can have at most " + MAX_LINES + " different items");
            }
            addLine(cart, variation, newQuantity);
        } else {
            existing.setQuantity(newQuantity);
        }

        return save(cart);
    }

    @Transactional
    public Cart updateItemQuantity(CartOwner owner, Long itemId, int quantity) {
        Cart cart = cartForWrite(owner, false);

        CartItem item = findItem(cart, itemId);
        validateStock(item.getProductVariation(), quantity);
        item.setQuantity(quantity);

        return save(cart);
    }

    @Transactional
    public Cart removeItem(CartOwner owner, Long itemId) {
        Cart cart = cartForWrite(owner, false);

        CartItem item = findItem(cart, itemId);
        cart.getItems().remove(item);

        return save(cart);
    }

    @Transactional
    public Cart clear(CartOwner owner) {
        Cart cart = cartForWrite(owner, false);

        cart.getItems().clear();

        return save(cart);
    }

    @Transactional
    public Cart applyCoupon(CartOwner owner, String code) {
        String normalizedCode = code.trim().toUpperCase();

        Coupon coupon = couponRepository.findByCode(normalizedCode)
                .orElseThrow(() -> new ResourceNotFoundException("Coupon not found: " + normalizedCode));

        Cart cart = cartForWrite(owner, false);

        coupon.validationError(cart.calculateSubtotal(pricingService.current()))
                .ifPresent(reason -> {
                    throw new InvalidCouponException(reason);
                });

        cart.setCoupon(coupon);

        return save(cart);
    }

    @Transactional
    public Cart removeCoupon(CartOwner owner) {
        Cart cart = cartForWrite(owner, false);

        cart.setCoupon(null);

        return save(cart);
    }

    /**
     * Called right after a visitor logs in: moves what they put in the guest cart into the account's cart.
     * Quantities are capped to the stock available and products no longer on sale are skipped, instead of
     * failing the whole login flow. The guest cart is deleted.
     */
    @Transactional
    public Cart mergeGuestCart(User user, String guestToken) {
        Cart target = getOrCreateUserCart(user);

        if (!GuestTokens.isValid(guestToken)) {
            throw new BadRequestException("Invalid " + GuestTokens.HEADER + " header");
        }

        cartRepository.findByGuestTokenHashForUpdate(GuestTokens.hash(guestToken)).ifPresent(guest -> {
            for (CartItem guestItem : new ArrayList<>(guest.getItems())) {
                ProductVariation variation = guestItem.getProductVariation();
                if (!isOnSale(variation)) {
                    continue;
                }

                CartItem existing = findByVariation(target, variation.getId());
                int wanted = (existing == null ? 0 : existing.getQuantity()) + guestItem.getQuantity();
                int quantity = Math.min(wanted, variation.getStockQuantity());
                if (quantity <= 0) {
                    continue;
                }

                if (existing != null) {
                    existing.setQuantity(quantity);
                } else if (target.getItems().size() < MAX_LINES) {
                    addLine(target, variation, quantity);
                }
            }

            if (target.getCoupon() == null && guest.getCoupon() != null) {
                target.setCoupon(guest.getCoupon());
            }
            cartRepository.delete(guest);
        });

        return save(target);
    }

    private Cart save(Cart cart) {
        dropCouponIfInvalid(cart, pricingService.current());
        cart.setUpdatedAt(LocalDateTime.now());
        return cartRepository.save(cart);
    }

    private void dropCouponIfInvalid(Cart cart, Pricing pricing) {
        if (cart.getCoupon() != null
                && cart.getCoupon().validationError(cart.calculateSubtotal(pricing)).isPresent()) {
            cart.setCoupon(null);
        }
    }

    /** The cart a write operation acts on. Only adding an item may create a guest cart. */
    private Cart cartForWrite(CartOwner owner, boolean createGuestCart) {
        if (owner.isUser()) {
            return getOrCreateUserCart(owner.user());
        }
        if (!owner.isGuest()) {
            throw new BadRequestException("Missing " + GuestTokens.HEADER + " header");
        }
        return findGuestCart(owner).orElseGet(() -> {
            if (!createGuestCart) {
                throw new ResourceNotFoundException("Cart not found");
            }
            String hash = GuestTokens.hash(owner.guestToken());
            cartRepository.insertGuestCartIfAbsent(hash, LocalDateTime.now());
            return cartRepository.findByGuestTokenHash(hash).orElseThrow();
        });
    }

    private java.util.Optional<Cart> findGuestCart(CartOwner owner) {
        return cartRepository.findByGuestTokenHash(GuestTokens.hash(owner.guestToken()));
    }

    private Cart getOrCreateUserCart(User user) {
        return cartRepository.findByUser(user).orElseGet(() -> {
            cartRepository.insertUserCartIfAbsent(user.getId(), LocalDateTime.now());
            return cartRepository.findByUser(user).orElseThrow();
        });
    }

    private void addLine(Cart cart, ProductVariation variation, int quantity) {
        CartItem item = new CartItem();
        item.setProductVariation(variation);
        item.setQuantity(quantity);
        item.setCreatedAt(LocalDateTime.now());
        cart.addItem(item);
    }

    private boolean isOnSale(ProductVariation variation) {
        return Boolean.TRUE.equals(variation.getActive()) && Boolean.TRUE.equals(variation.getProduct().getActive());
    }

    private CartItem findByVariation(Cart cart, Long variationId) {
        return cart.getItems().stream()
                .filter(i -> i.getProductVariation().getId().equals(variationId))
                .findFirst()
                .orElse(null);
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
