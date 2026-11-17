package br.com.ecommerce.backend.service;

import br.com.ecommerce.backend.dto.ShippingOptionResponse;
import br.com.ecommerce.backend.entity.Address;
import br.com.ecommerce.backend.entity.Cart;
import br.com.ecommerce.backend.entity.CartItem;
import br.com.ecommerce.backend.entity.ProductVariation;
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
            Address address,
            ShippingOptionResponse shipping,
            BigDecimal subtotal,
            BigDecimal discount,
            BigDecimal total
    ) {
    }

    private final CartService cartService;
    private final AddressService addressService;
    private final ShippingService shippingService;

    @Transactional
    public Checkout prepare(User user, Long addressId, ShippingMethod shippingMethod) {
        Address address = addressService.findOwned(user, addressId);
        Cart cart = cartService.getCart(user);

        if (cart.getItems().isEmpty()) {
            throw new EmptyCartException("Cart is empty");
        }

        cart.getItems().forEach(this::ensureAvailable);

        BigDecimal subtotal = cart.calculateSubtotal();
        BigDecimal discount = cart.calculateDiscount();
        BigDecimal orderValue = subtotal.subtract(discount);

        ShippingOptionResponse shipping = shippingService.calculateOptions(address.getState(), orderValue).stream()
                .filter(option -> option.method() == shippingMethod)
                .findFirst()
                .orElseThrow();

        return new Checkout(cart, address, shipping, subtotal, discount, orderValue.add(shipping.price()));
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
