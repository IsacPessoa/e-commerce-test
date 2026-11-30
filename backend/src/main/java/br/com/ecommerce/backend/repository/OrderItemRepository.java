package br.com.ecommerce.backend.repository;

import br.com.ecommerce.backend.dto.TopProductResponse;
import br.com.ecommerce.backend.entity.OrderItem;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDateTime;
import java.util.List;

public interface OrderItemRepository extends JpaRepository<OrderItem, Long> {

    @Query("""
            select new br.com.ecommerce.backend.dto.TopProductResponse(
                    p.id, p.name, sum(oi.quantity), sum(oi.unitPrice * oi.quantity))
            from OrderItem oi
            join oi.order o
            join oi.productVariation v
            join v.product p
            where o.status not in (br.com.ecommerce.backend.entity.OrderStatus.CANCELED,
                                   br.com.ecommerce.backend.entity.OrderStatus.AWAITING_PAYMENT)
              and o.createdAt >= :from and o.createdAt < :to
            group by p.id, p.name
            order by sum(oi.quantity) desc, sum(oi.unitPrice * oi.quantity) desc, p.id asc
            """)
    List<TopProductResponse> topProducts(@Param("from") LocalDateTime from, @Param("to") LocalDateTime to,
                                         Pageable pageable);
}
