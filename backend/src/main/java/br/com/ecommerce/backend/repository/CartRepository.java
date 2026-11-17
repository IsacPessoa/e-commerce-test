package br.com.ecommerce.backend.repository;

import br.com.ecommerce.backend.entity.Cart;
import br.com.ecommerce.backend.entity.User;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDateTime;
import java.util.Optional;

public interface CartRepository extends JpaRepository<Cart, Long> {

    Optional<Cart> findByUser(User user);

    Optional<Cart> findByGuestTokenHash(String guestTokenHash);

    /** Row lock: two merges of the same guest cart (a double-fired login effect) run one after the other. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select c from Cart c where c.guestTokenHash = :hash")
    Optional<Cart> findByGuestTokenHashForUpdate(@Param("hash") String hash);

    // Race-safe creation: parallel first requests (e.g. the page loading the cart twice while a merge runs)
    // must not fail on the unique constraint. Timestamps come from the app so they share its clock.
    @Modifying
    @Query(value = "insert into carts (user_id, created_at, updated_at) values (:userId, :now, :now) "
            + "on conflict (user_id) do nothing", nativeQuery = true)
    void insertUserCartIfAbsent(@Param("userId") Long userId, @Param("now") LocalDateTime now);

    @Modifying
    @Query(value = "insert into carts (guest_token_hash, created_at, updated_at) values (:hash, :now, :now) "
            + "on conflict (guest_token_hash) do nothing", nativeQuery = true)
    void insertGuestCartIfAbsent(@Param("hash") String hash, @Param("now") LocalDateTime now);

    /** Abandoned guest carts; cart_items go with them (ON DELETE CASCADE). */
    @Modifying
    @Query("delete from Cart c where c.user is null and c.updatedAt < :limit")
    int deleteStaleGuestCarts(@Param("limit") LocalDateTime limit);
}
