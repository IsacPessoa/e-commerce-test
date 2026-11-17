package br.com.ecommerce.backend.service;

import br.com.ecommerce.backend.entity.Order;
import br.com.ecommerce.backend.entity.ProductVariation;
import br.com.ecommerce.backend.entity.StockMovement;
import br.com.ecommerce.backend.entity.StockReason;
import br.com.ecommerce.backend.entity.User;
import br.com.ecommerce.backend.exception.BadRequestException;
import br.com.ecommerce.backend.exception.InsufficientStockException;
import br.com.ecommerce.backend.repository.ProductVariationRepository;
import br.com.ecommerce.backend.repository.StockMovementRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;

@Service
@RequiredArgsConstructor
public class StockService {

    private final ProductVariationRepository variationRepository;
    private final StockMovementRepository movementRepository;

    @Transactional(propagation = Propagation.MANDATORY)
    public StockMovement apply(ProductVariation variation, int delta, StockReason reason,
                               String note, Order order, User actor) {
        if (!reason.acceptsDelta(delta)) {
            throw new BadRequestException(
                    "A " + reason + " movement does not accept a change of " + delta + " unit(s)");
        }

        int updated = delta > 0
                ? variationRepository.incrementStock(variation.getId(), delta)
                : variationRepository.decrementStock(variation.getId(), -delta);

        if (updated == 0) {
            throw new InsufficientStockException("Insufficient stock for SKU " + variation.getSku());
        }

        int balance = variationRepository.findStockById(variation.getId()).orElseThrow();

        return movementRepository.save(newMovement(variation, delta, balance, reason, note, order, actor));
    }

    @Transactional(propagation = Propagation.MANDATORY)
    public void recordInitialBalance(ProductVariation variation, User actor) {
        int stock = variation.getStockQuantity();
        if (stock > 0) {
            movementRepository.save(newMovement(
                    variation, stock, stock, StockReason.INITIAL, "Initial stock", null, actor));
        }
    }

    private StockMovement newMovement(ProductVariation variation, int delta, int balance,
                                      StockReason reason, String note, Order order, User actor) {
        StockMovement movement = new StockMovement();
        movement.setProductVariation(variation);
        movement.setDelta(delta);
        movement.setBalanceAfter(balance);
        movement.setReason(reason);
        movement.setNote(note);
        movement.setOrder(order);
        movement.setCreatedBy(actor);
        movement.setCreatedAt(LocalDateTime.now());
        return movement;
    }
}
