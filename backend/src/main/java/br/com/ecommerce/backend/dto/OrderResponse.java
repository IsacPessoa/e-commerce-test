package br.com.ecommerce.backend.dto;

import br.com.ecommerce.backend.entity.Order;
import br.com.ecommerce.backend.entity.OrderItem;
import br.com.ecommerce.backend.entity.OrderStatus;
import br.com.ecommerce.backend.entity.Product;
import br.com.ecommerce.backend.entity.ShippingAddress;
import br.com.ecommerce.backend.entity.ShippingMethod;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

public record OrderResponse(
        Long id,
        String number,
        OrderStatus status,
        LocalDateTime createdAt,
        List<Item> items,
        DeliveryAddress shippingAddress,
        String couponCode,
        BigDecimal subtotal,
        BigDecimal discount,
        ShippingMethod shippingMethod,
        BigDecimal shippingPrice,
        Integer shippingDays,
        BigDecimal total,
        Payment payment,
        List<Event> timeline,
        Shipment shipment,
        String accessToken
) {

    /** Link token of a guest order; only included in the response that places the order. */
    public OrderResponse withAccessToken(String token) {
        return new OrderResponse(id, number, status, createdAt, items, shippingAddress, couponCode, subtotal,
                discount, shippingMethod, shippingPrice, shippingDays, total, payment, timeline, shipment, token);
    }


    /** unitPrice is what was charged; listPrice is the normal price at that moment (they differ on a promotion). */
    public record Item(Long productId, String productName, String sku, String size, String color,
                       BigDecimal unitPrice, BigDecimal listPrice, String promotionName, Integer quantity,
                       BigDecimal subtotal, String imageUrl) {
    }

    public record DeliveryAddress(String recipient, String cep, String street, String number,
                                  String complement, String neighborhood, String city, String state) {
    }

    /** Null until the order is dispatched. */
    public record Shipment(String carrier, String trackingCode, String trackingUrl) {
    }

    public record Payment(String transactionId, String cardBrand, String cardLast4) {
    }

    public record Event(OrderStatus status, String note, LocalDateTime at) {
    }

    /** The order keeps its own snapshot of name/price; the photo is looked up live from the product. */
    private static Item toItem(OrderItem i) {
        Product product = i.getProductVariation() == null ? null : i.getProductVariation().getProduct();
        return new Item(
                product == null ? null : product.getId(),
                i.getProductName(), i.getSku(), i.getSize(), i.getColor(),
                i.getUnitPrice(), i.getListPrice(), i.getPromotionName(), i.getQuantity(),
                i.getUnitPrice().multiply(BigDecimal.valueOf(i.getQuantity())),
                product == null ? null : ImageResponse.urlOf(product.getMainImage()));
    }

    public static OrderResponse from(Order order) {
        List<Item> items = order.getItems().stream()
                .map(OrderResponse::toItem)
                .toList();

        ShippingAddress a = order.getShippingAddress();
        DeliveryAddress address = new DeliveryAddress(a.getRecipient(), a.getCep(), a.getStreet(), a.getNumber(),
                a.getComplement(), a.getNeighborhood(), a.getCity(), a.getState());

        List<Event> timeline = order.getHistory().stream()
                .map(h -> new Event(h.getStatus(), h.getNote(), h.getCreatedAt()))
                .toList();

        return new OrderResponse(
                order.getId(),
                "PED-" + order.getId(),
                order.getStatus(),
                order.getCreatedAt(),
                items,
                address,
                order.getCouponCode(),
                order.getSubtotal(),
                order.getDiscount(),
                order.getShippingMethod(),
                order.getShippingPrice(),
                order.getShippingDays(),
                order.getTotal(),
                new Payment(order.getPaymentTransactionId(), order.getPaymentCardBrand(), order.getPaymentCardLast4()),
                timeline,
                order.getTrackingCode() == null ? null
                        : new Shipment(order.getCarrier(), order.getTrackingCode(), order.getTrackingUrl()),
                null);
    }
}
