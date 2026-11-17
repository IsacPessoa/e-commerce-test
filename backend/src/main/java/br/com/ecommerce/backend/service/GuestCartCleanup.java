package br.com.ecommerce.backend.service;

import br.com.ecommerce.backend.repository.CartRepository;
import lombok.RequiredArgsConstructor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;

/** Visitors abandon carts all the time; without this the table would only ever grow. */
@Component
@RequiredArgsConstructor
public class GuestCartCleanup {

    private static final Logger log = LoggerFactory.getLogger(GuestCartCleanup.class);

    private final CartRepository cartRepository;

    @Value("${app.guest.cart-retention-days}")
    private int retentionDays;

    // Transactional here, not only on a helper: a self-call would skip the proxy, and a bulk delete needs one.
    @Scheduled(cron = "0 30 3 * * *")
    @Transactional
    public int purge() {
        int removed = cartRepository.deleteStaleGuestCarts(LocalDateTime.now().minusDays(retentionDays));
        if (removed > 0) {
            log.info("Removed {} abandoned guest carts", removed);
        }
        return removed;
    }
}
