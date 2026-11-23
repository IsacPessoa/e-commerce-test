package br.com.ecommerce.backend.it;

import br.com.ecommerce.backend.entity.Cart;
import br.com.ecommerce.backend.repository.CartRepository;
import br.com.ecommerce.backend.security.GuestTokens;
import br.com.ecommerce.backend.service.GuestCartCleanup;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;

import static org.assertj.core.api.Assertions.assertThat;

/** Runs inside a transaction that is rolled back, so nothing is left behind for the other tests. */
@Transactional
class GuestCartCleanupIT extends AbstractIT {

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
