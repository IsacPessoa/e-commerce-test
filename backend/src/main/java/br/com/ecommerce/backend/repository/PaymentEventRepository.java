package br.com.ecommerce.backend.repository;

import br.com.ecommerce.backend.entity.PaymentEvent;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface PaymentEventRepository extends JpaRepository<PaymentEvent, String> {

    /**
     * Records the event and returns 1, or returns 0 when it was already recorded. It is a single atomic statement,
     * so two copies of the same event arriving at the same instant cannot both win: the second waits for the
     * first transaction and then finds the row.
     */
    @Modifying
    @Query(value = "insert into payment_events (event_id, provider, type) values (:id, :provider, :type) "
            + "on conflict (event_id) do nothing", nativeQuery = true)
    int insertIfNew(@Param("id") String id, @Param("provider") String provider, @Param("type") String type);
}
