package br.com.ecommerce.backend.entity;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;

@Entity
@Table(name = "order_items")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class OrderItem {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne
    @JoinColumn(name = "order_id")
    private Order order;

    @ManyToOne
    @JoinColumn(name = "product_variation_id")
    private ProductVariation productVariation;

    @Column(name = "product_name")
    private String productName;

    private String sku;

    private String size;

    private String color;

    /** Price actually charged per unit (already with any promotion). */
    @Column(name = "unit_price")
    private BigDecimal unitPrice;

    /** What the unit costs without promotion, frozen at purchase time. */
    @Column(name = "list_price")
    private BigDecimal listPrice;

    @Column(name = "promotion_name")
    private String promotionName;

    private Integer quantity;
}
