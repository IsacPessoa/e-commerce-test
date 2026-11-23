package br.com.ecommerce.backend.service;

import br.com.ecommerce.backend.dto.ShippingOptionResponse;
import br.com.ecommerce.backend.entity.Cart;
import br.com.ecommerce.backend.entity.CartItem;
import br.com.ecommerce.backend.entity.ProductVariation;
import br.com.ecommerce.backend.entity.ShippingAddress;
import br.com.ecommerce.backend.entity.ShippingMethod;
import br.com.ecommerce.backend.entity.User;
import br.com.ecommerce.backend.exception.EmptyCartException;
import br.com.ecommerce.backend.exception.InsufficientStockException;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;

@Service
@RequiredArgsConstructor
public class CheckoutService {

    public record Checkout(
            Cart cart,
            ShippingAddress destination,
            ShippingOptionResponse shipping,
            Pricing pricing,
            BigDecimal subtotal,
            BigDecimal discount,
            BigDecimal total
    ) {
    }

    private final CartService cartService;
    private final AddressService addressService;
    private final ShippingService shippingService;
    private final PricingService pricingService;

    @Transactional
    public Checkout prepareForUser(User user, Long addressId, ShippingMethod shippingMethod) {
        ShippingAddress destination = AddressService.snapshotOf(addressService.findOwned(user, addressId));
        return prepare(CartOwner.ofUser(user), destination, shippingMethod);
    }

    /** For a visitor the address is typed at checkout and nothing is saved, so it comes as a ready snapshot. */
    @Transactional
    public Checkout prepareForGuest(CartOwner owner, ShippingAddress destination, ShippingMethod shippingMethod) {
        return prepare(owner, destination, shippingMethod);
    }

    private Checkout prepare(CartOwner owner, ShippingAddress destination, ShippingMethod shippingMethod) {
        Cart cart = cartService.getCart(owner);
        if (cart.getItems().isEmpty()) {
            throw new EmptyCartException("Cart is empty");
        }

        cart.getItems().forEach(this::ensureAvailable);

        // One snapshot of the prices for everything below (and for the order built from this checkout).
        Pricing pricing = pricingService.current();
        BigDecimal subtotal = cart.calculateSubtotal(pricing);
        BigDecimal discount = cart.calculateDiscount(pricing);
        BigDecimal orderValue = subtotal.subtract(discount);

        ShippingOptionResponse shipping = shippingService.calculateOptions(destination.getState(), orderValue).stream()
                .filter(option -> option.method() == shippingMethod)
                .findFirst()
                .orElseThrow();

        return new Checkout(cart, destination, shipping, pricing, subtotal, discount, orderValue.add(shipping.price()));
    }

    private void ensureAvailable(CartItem item) {
        ProductVariation variation = item.getProductVariation();

        boolean available = Boolean.TRUE.equals(variation.getActive())
                && Boolean.TRUE.equals(variation.getProduct().getActive());

        if (!available) {
            throw new InsufficientStockException(
                    "SKU " + variation.getSku() + " is no longer available, remove it from the cart");
        }
        if (item.getQuantity() > variation.getStockQuantity()) {
            throw new InsufficientStockException(
                    "Insufficient stock for SKU " + variation.getSku()
                            + ": requested " + item.getQuantity()
                            + ", available " + variation.getStockQuantity());
        }
    }
}
