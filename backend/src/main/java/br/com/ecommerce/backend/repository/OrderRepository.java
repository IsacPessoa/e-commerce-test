package br.com.ecommerce.backend.repository;

import br.com.ecommerce.backend.entity.Order;
import br.com.ecommerce.backend.entity.OrderStatus;
import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface OrderRepository extends JpaRepository<Order, Long> {

    @EntityGraph(attributePaths = "items")
    List<Order> findByUserIdOrderByCreatedAtDescIdDesc(Long userId);

    Optional<Order> findByIdAndUserId(Long id, Long userId);

    // Admin listings. The customer is fetched with the page; items are batch-loaded (see Order.items),
    // because fetching a collection together with a page would paginate in memory.
    @EntityGraph(attributePaths = "user")
    Page<Order> findAllBy(Pageable pageable);

    // ---- admin dashboard ----------------------------------------------------------------------------------

    interface SalesTotals {
        BigDecimal getRevenue();

        Long getOrders();
    }

    interface DailySales {
        LocalDate getDay();

        BigDecimal getRevenue();

        Long getOrders();
    }

    interface StatusCount {
        OrderStatus getStatus();

        Long getTotal();
    }

    @Query("""
            select coalesce(sum(o.total), 0) as revenue, count(o) as orders
            from Order o
            where o.status not in (br.com.ecommerce.backend.entity.OrderStatus.CANCELED,
                                   br.com.ecommerce.backend.entity.OrderStatus.AWAITING_PAYMENT)
              and o.createdAt >= :from and o.createdAt < :to
            """)
    SalesTotals salesBetween(@Param("from") LocalDateTime from, @Param("to") LocalDateTime to);

    @Query("""
            select cast(o.createdAt as LocalDate) as day, sum(o.total) as revenue, count(o) as orders
            from Order o
            where o.status not in (br.com.ecommerce.backend.entity.OrderStatus.CANCELED,
                                   br.com.ecommerce.backend.entity.OrderStatus.AWAITING_PAYMENT)
              and o.createdAt >= :from and o.createdAt < :to
            group by cast(o.createdAt as LocalDate)
            order by cast(o.createdAt as LocalDate)
            """)
    List<DailySales> dailySalesBetween(@Param("from") LocalDateTime from, @Param("to") LocalDateTime to);

    @Query("select o.status as status, count(o) as total from Order o group by o.status")
    List<StatusCount> countByStatus();

    long countByStatusAndCreatedAtGreaterThanEqualAndCreatedAtLessThan(
            OrderStatus status, LocalDateTime from, LocalDateTime to);

    long countByStatusInAndCreatedAtBefore(Collection<OrderStatus> statuses, LocalDateTime limit);

    @EntityGraph(attributePaths = "user")
    Page<Order> findByStatus(OrderStatus status, Pageable pageable);

    /** The order a payment notification is about. Not locked: the caller locks it by id afterwards. */
    @Query("select o.id from Order o where o.paymentTransactionId = :reference")
    Optional<Long> findIdByPaymentReference(@Param("reference") String reference);

    /** Orders whose payment window has closed and that nobody paid. */
    @Query("""
            select o.id from Order o
            where o.status = br.com.ecommerce.backend.entity.OrderStatus.AWAITING_PAYMENT
              and o.paymentExpiresAt < :now
            order by o.id
            """)
    List<Long> findExpiredAwaitingPayment(@Param("now") LocalDateTime now);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select o from Order o where o.id = :id")
    Optional<Order> findByIdForUpdate(@Param("id") Long id);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select o from Order o where o.id = :id and o.user.id = :userId")
    Optional<Order> findByIdAndUserIdForUpdate(@Param("id") Long id, @Param("userId") Long userId);
}
