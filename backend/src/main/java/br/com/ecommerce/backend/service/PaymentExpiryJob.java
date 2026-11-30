package br.com.ecommerce.backend.service;

import br.com.ecommerce.backend.repository.OrderRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;
import java.util.List;

/**
 * An unpaid order holds stock (and maybe a single-use coupon). When its window closes, this gives them back so
 * somebody else can buy. Each order is handled in its own transaction, so one bad row cannot block the rest.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class PaymentExpiryJob {

    private final OrderRepository orderRepository;
    private final OrderService orderService;

    @Scheduled(fixedDelayString = "${app.payment.expiry-check-ms:60000}")
    public void run() {
        List<Long> expired = orderRepository.findExpiredAwaitingPayment(LocalDateTime.now());
        for (Long id : expired) {
            try {
                orderService.expireIfUnpaid(id);
            } catch (RuntimeException ex) {
                log.error("Could not expire unpaid order {}", id, ex);
            }
        }
        if (!expired.isEmpty()) {
            log.info("Checked {} unpaid order(s) past their payment window", expired.size());
        }
    }
}
