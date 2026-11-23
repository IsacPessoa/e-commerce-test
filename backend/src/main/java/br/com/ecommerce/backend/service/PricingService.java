package br.com.ecommerce.backend.service;

import br.com.ecommerce.backend.repository.PromotionRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;

@Service
@RequiredArgsConstructor
public class PricingService {

    private final PromotionRepository promotionRepository;

    /** The prices in force right now (one query for the whole catalog). */
    @Transactional(readOnly = true)
    public Pricing current() {
        return new Pricing(promotionRepository.findRunningAt(LocalDateTime.now()));
    }
}
