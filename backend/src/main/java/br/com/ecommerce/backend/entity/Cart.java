package br.com.ecommerce.backend.entity;

import br.com.ecommerce.backend.service.Pricing;
import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

@Entity
@Table(name = "carts")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class Cart {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @OneToOne
    @JoinColumn(name = "user_id")
    private User user;

    /** SHA-256 of the secret token of a guest cart; null when the cart belongs to a user. */
    @Column(name = "guest_token_hash")
    private String guestTokenHash;

    @ManyToOne
    @JoinColumn(name = "coupon_id")
    private Coupon coupon;

    @Column(name = "created_at")
    private LocalDateTime createdAt;

    @Column(name = "updated_at")
    private LocalDateTime updatedAt;

    @OneToMany(mappedBy = "cart", cascade = CascadeType.ALL, orphanRemoval = true)
    private List<CartItem> items = new ArrayList<>();

    public void addItem(CartItem item) {
        items.add(item);
        item.setCart(this);
    }

    /** Sum of what the items cost right now (promotions included). */
    public BigDecimal calculateSubtotal(Pricing pricing) {
        return items.stream()
                .map(i -> pricing.unitPrice(i.getProductVariation()).multiply(BigDecimal.valueOf(i.getQuantity())))
                .reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    public BigDecimal calculateDiscount(Pricing pricing) {
        if (coupon == null) {
            return BigDecimal.ZERO;
        }
        BigDecimal subtotal = calculateSubtotal(pricing);
        if (coupon.validationError(subtotal).isPresent()) {
            return BigDecimal.ZERO;
        }
        return coupon.calculateDiscount(subtotal);
    }
}
