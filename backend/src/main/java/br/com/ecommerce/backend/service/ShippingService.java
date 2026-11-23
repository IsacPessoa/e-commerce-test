package br.com.ecommerce.backend.service;

import br.com.ecommerce.backend.dto.CepResponse;
import br.com.ecommerce.backend.dto.ShippingEstimateResponse;
import br.com.ecommerce.backend.dto.ShippingOptionResponse;
import br.com.ecommerce.backend.dto.ShippingQuoteResponse;
import br.com.ecommerce.backend.entity.Address;
import br.com.ecommerce.backend.entity.Cart;
import br.com.ecommerce.backend.entity.ShippingMethod;
import br.com.ecommerce.backend.entity.User;
import br.com.ecommerce.backend.exception.BadRequestException;
import br.com.ecommerce.backend.exception.EmptyCartException;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Service
@RequiredArgsConstructor
public class ShippingService {

    private static final BigDecimal FREE_SHIPPING_THRESHOLD = new BigDecimal("300.00");

    private enum Region {
        SUDESTE("15.00", 5, "28.00", 2, "SP", "RJ", "MG", "ES"),
        SUL("22.00", 7, "38.00", 3, "PR", "SC", "RS"),
        CENTRO_OESTE("25.00", 8, "42.00", 4, "DF", "GO", "MT", "MS"),
        NORDESTE("30.00", 10, "50.00", 5, "BA", "SE", "AL", "PE", "PB", "RN", "CE", "PI", "MA"),
        NORTE("38.00", 12, "60.00", 7, "AC", "AM", "AP", "PA", "RO", "RR", "TO");

        private final BigDecimal economyPrice;
        private final int economyDays;
        private final BigDecimal expressPrice;
        private final int expressDays;
        private final String[] states;

        Region(String economyPrice, int economyDays, String expressPrice, int expressDays, String... states) {
            this.economyPrice = new BigDecimal(economyPrice);
            this.economyDays = economyDays;
            this.expressPrice = new BigDecimal(expressPrice);
            this.expressDays = expressDays;
            this.states = states;
        }
    }

    private static final Map<String, Region> REGION_BY_STATE = new HashMap<>();

    static {
        for (Region region : Region.values()) {
            for (String state : region.states) {
                REGION_BY_STATE.put(state, region);
            }
        }
    }

    private final CartService cartService;
    private final AddressService addressService;
    private final CepService cepService;
    private final PricingService pricingService;

    @Transactional
    public ShippingQuoteResponse quote(User user, Long addressId) {
        Address address = addressService.findOwned(user, addressId);
        Cart cart = cartService.getCart(CartOwner.ofUser(user));

        if (cart.getItems().isEmpty()) {
            throw new EmptyCartException("Cart is empty");
        }

        Pricing pricing = pricingService.current();
        BigDecimal orderValue = cart.calculateSubtotal(pricing).subtract(cart.calculateDiscount(pricing));

        return new ShippingQuoteResponse(
                address.getId(),
                address.getState(),
                orderValue,
                FREE_SHIPPING_THRESHOLD,
                calculateOptions(address.getState(), orderValue));
    }

    public ShippingEstimateResponse estimate(String cep, BigDecimal orderValue) {
        if (orderValue.signum() < 0) {
            throw new BadRequestException("Order value cannot be negative");
        }

        CepResponse place = cepService.lookup(cep);

        return new ShippingEstimateResponse(
                place.city() + "/" + place.state(),
                place.state(),
                calculateOptions(place.state().toUpperCase(), orderValue));
    }

    /** Quote by UF only (no CEP lookup): what a visitor at checkout has already typed. */
    public ShippingEstimateResponse estimateForState(String state, BigDecimal orderValue) {
        String uf = state == null ? "" : state.trim().toUpperCase();
        if (!REGION_BY_STATE.containsKey(uf)) {
            throw new BadRequestException("Unknown state: " + state);
        }
        if (orderValue.signum() < 0) {
            throw new BadRequestException("Order value cannot be negative");
        }
        return new ShippingEstimateResponse(uf, uf, calculateOptions(uf, orderValue));
    }

    public List<ShippingOptionResponse> calculateOptions(String state, BigDecimal orderValue) {
        Region region = REGION_BY_STATE.get(state);
        if (region == null) {
            throw new IllegalStateException("No shipping region configured for state " + state);
        }

        boolean free = orderValue.compareTo(FREE_SHIPPING_THRESHOLD) >= 0;
        BigDecimal economyPrice = free ? new BigDecimal("0.00") : region.economyPrice;

        return List.of(
                new ShippingOptionResponse(ShippingMethod.ECONOMICO, economyPrice, region.economyDays, free),
                new ShippingOptionResponse(ShippingMethod.EXPRESSO, region.expressPrice, region.expressDays, false));
    }
}
