package br.com.ecommerce.backend.entity;

import jakarta.persistence.*;
import org.hibernate.annotations.BatchSize;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

@Entity
@Table(name = "orders")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class Order {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne
    @JoinColumn(name = "user_id")
    private User user;

    @Enumerated(EnumType.STRING)
    private OrderStatus status;

    @Column(name = "coupon_code")
    private String couponCode;

    private BigDecimal subtotal;

    private BigDecimal discount;

    @Enumerated(EnumType.STRING)
    @Column(name = "shipping_method")
    private ShippingMethod shippingMethod;

    @Column(name = "shipping_price")
    private BigDecimal shippingPrice;

    @Column(name = "shipping_days")
    private Integer shippingDays;

    private BigDecimal total;

    @Embedded
    private ShippingAddress shippingAddress;

    @Column(name = "payment_transaction_id")
    private String paymentTransactionId;

    @Column(name = "payment_card_brand")
    private String paymentCardBrand;

    @Column(name = "payment_card_last4")
    private String paymentCardLast4;

    @Column(name = "created_at")
    private LocalDateTime createdAt;

    @Column(name = "updated_at")
    private LocalDateTime updatedAt;

    @OneToMany(mappedBy = "order", cascade = CascadeType.ALL, orphanRemoval = true)
    @BatchSize(size = 50)
    private List<OrderItem> items = new ArrayList<>();

    @OneToMany(mappedBy = "order", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("createdAt ASC, id ASC")
    private List<OrderStatusHistory> history = new ArrayList<>();

    public void addItem(OrderItem item) {
        items.add(item);
        item.setOrder(this);
    }

    public void addHistory(OrderStatus status, String note) {
        OrderStatusHistory entry = new OrderStatusHistory();
        entry.setStatus(status);
        entry.setNote(note);
        entry.setCreatedAt(LocalDateTime.now());
        entry.setOrder(this);
        history.add(entry);
    }
}
