package br.com.ecommerce.backend.service;

import br.com.ecommerce.backend.entity.Cart;
import br.com.ecommerce.backend.repository.CartRepository;
import br.com.ecommerce.backend.security.GuestTokens;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;

import static org.assertj.core.api.Assertions.assertThat;

/** Runs against the dev database but inside a transaction that is rolled back, so nothing is left behind. */
@SpringBootTest
@Transactional
class GuestCartCleanupTest {

    @Autowired
    GuestCartCleanup cleanup;

    @Autowired
    CartRepository carts;

    @Autowired
    EntityManager em;

    private Cart guestCart(String seed, LocalDateTime updatedAt) {
        Cart cart = new Cart();
        cart.setGuestTokenHash(GuestTokens.hash(seed.repeat(40)));
        cart.setCreatedAt(updatedAt);
        cart.setUpdatedAt(updatedAt);
        return carts.save(cart);
    }

    @Test
    void removesOnlyOldGuestCarts() {
        Cart old = guestCart("o", LocalDateTime.now().minusDays(45));
        Cart recent = guestCart("r", LocalDateTime.now().minusDays(2));
        em.flush();

        int removed = cleanup.purge();
        em.clear();

        assertThat(removed).isGreaterThanOrEqualTo(1);
        assertThat(carts.findById(old.getId())).isEmpty();
        assertThat(carts.findById(recent.getId())).isPresent();
    }

    @Test
    void neverTouchesCartsOfUsers() {
        // Every cart that belongs to a user must survive, however old.
        long userCartsBefore = carts.findAll().stream().filter(c -> c.getUser() != null).count();

        cleanup.purge();
        em.clear();

        assertThat(carts.findAll().stream().filter(c -> c.getUser() != null).count()).isEqualTo(userCartsBefore);
    }
}
