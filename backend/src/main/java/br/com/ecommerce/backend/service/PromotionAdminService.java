package br.com.ecommerce.backend.service;

import br.com.ecommerce.backend.dto.PromotionRequest;
import br.com.ecommerce.backend.entity.Product;
import br.com.ecommerce.backend.entity.Promotion;
import br.com.ecommerce.backend.exception.BadRequestException;
import br.com.ecommerce.backend.exception.ResourceNotFoundException;
import br.com.ecommerce.backend.repository.ProductRepository;
import br.com.ecommerce.backend.repository.PromotionRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

@Service
@RequiredArgsConstructor
public class PromotionAdminService {

    private final PromotionRepository promotionRepository;
    private final ProductRepository productRepository;

    @Transactional(readOnly = true)
    public List<Promotion> list() {
        return promotionRepository.findAllByOrderByIdDesc();
    }

    @Transactional(readOnly = true)
    public Promotion get(Long id) {
        return find(id);
    }

    @Transactional
    public Promotion create(PromotionRequest request) {
        // Creating something that is already over is almost certainly a typo in the date.
        if (request.endsAt() != null && !request.endsAt().isAfter(LocalDateTime.now())) {
            throw new BadRequestException("The end date must be in the future");
        }
        Promotion promotion = new Promotion();
        promotion.setActive(true);
        promotion.setCreatedAt(LocalDateTime.now());
        apply(promotion, request);
        return promotionRepository.save(promotion);
    }

    @Transactional
    public Promotion update(Long id, PromotionRequest request) {
        Promotion promotion = find(id);
        apply(promotion, request);
        return promotion;
    }

    @Transactional
    public Promotion setActive(Long id, boolean active) {
        Promotion promotion = find(id);
        promotion.setActive(active);
        return promotion;
    }

    /** Safe to delete at any time: orders keep their own copy of the promotion name and prices. */
    @Transactional
    public void delete(Long id) {
        promotionRepository.delete(find(id));
    }

    private Promotion find(Long id) {
        return promotionRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Promotion not found with id: " + id));
    }

    private void apply(Promotion promotion, PromotionRequest request) {
        if (request.startsAt() != null && request.endsAt() != null && !request.endsAt().isAfter(request.startsAt())) {
            throw new BadRequestException("The end date must be after the start date");
        }

        String category = request.category() == null || request.category().isBlank() ? null : request.category().trim();
        Set<Long> ids = request.productIds() == null ? Set.of() : new HashSet<>(request.productIds());
        if (category == null && ids.isEmpty()) {
            throw new BadRequestException("Choose at least one product or a category for the promotion");
        }

        Set<Product> products = new HashSet<>(productRepository.findAllById(ids));
        if (products.size() != ids.size()) {
            throw new ResourceNotFoundException("One or more products were not found");
        }

        promotion.setName(request.name().trim());
        promotion.setDiscountPercent(request.discountPercent());
        promotion.setStartsAt(request.startsAt());
        promotion.setEndsAt(request.endsAt());
        promotion.setCategory(category);
        promotion.getProducts().clear();
        promotion.getProducts().addAll(products);
    }
}
