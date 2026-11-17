package br.com.ecommerce.backend.dto;

import br.com.ecommerce.backend.entity.Order;
import br.com.ecommerce.backend.entity.OrderStatus;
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
        List<Event> timeline
) {

    public record Item(String productName, String sku, String size, String color,
                       BigDecimal unitPrice, Integer quantity, BigDecimal subtotal) {
    }

    public record DeliveryAddress(String recipient, String cep, String street, String number,
                                  String complement, String neighborhood, String city, String state) {
    }

    public record Payment(String transactionId, String cardBrand, String cardLast4) {
    }

    public record Event(OrderStatus status, String note, LocalDateTime at) {
    }

    public static OrderResponse from(Order order) {
        List<Item> items = order.getItems().stream()
                .map(i -> new Item(i.getProductName(), i.getSku(), i.getSize(), i.getColor(),
                        i.getUnitPrice(), i.getQuantity(),
                        i.getUnitPrice().multiply(BigDecimal.valueOf(i.getQuantity()))))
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
                timeline);
    }
}
