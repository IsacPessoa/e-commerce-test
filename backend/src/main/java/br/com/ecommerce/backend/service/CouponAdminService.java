package br.com.ecommerce.backend.service;

import br.com.ecommerce.backend.dto.CreateCouponRequest;
import br.com.ecommerce.backend.dto.UpdateCouponRequest;
import br.com.ecommerce.backend.entity.Coupon;
import br.com.ecommerce.backend.entity.DiscountType;
import br.com.ecommerce.backend.exception.BadRequestException;
import br.com.ecommerce.backend.exception.ConflictException;
import br.com.ecommerce.backend.exception.ResourceNotFoundException;
import br.com.ecommerce.backend.repository.CouponRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

@Service
@RequiredArgsConstructor
public class CouponAdminService {

    private final CouponRepository couponRepository;

    @Transactional(readOnly = true)
    public List<Coupon> list() {
        return couponRepository.findAll(Sort.by(Sort.Order.desc("id")));
    }

    @Transactional(readOnly = true)
    public Coupon get(Long id) {
        return find(id);
    }

    @Transactional
    public Coupon create(CreateCouponRequest request) {
        // Same normalization the cart uses when a customer types the code.
        String code = request.code().trim().toUpperCase();
        validateRules(request.discountType(), request.discountValue(), request.startsAt(), request.expiresAt());

        if (couponRepository.findByCode(code).isPresent()) {
            throw new ConflictException("Coupon code already in use: " + code);
        }

        Coupon coupon = new Coupon();
        coupon.setCode(code);
        coupon.setUsedCount(0);
        coupon.setActive(true);
        coupon.setCreatedAt(LocalDateTime.now());
        apply(coupon, request.discountType(), request.discountValue(), request.minOrderValue(),
                request.startsAt(), request.expiresAt(), request.maxUses());
        return couponRepository.save(coupon);
    }

    @Transactional
    public Coupon update(Long id, UpdateCouponRequest request) {
        validateRules(request.discountType(), request.discountValue(), request.startsAt(), request.expiresAt());

        Coupon coupon = find(id);
        apply(coupon, request.discountType(), request.discountValue(), request.minOrderValue(),
                request.startsAt(), request.expiresAt(), request.maxUses());
        return coupon;
    }

    @Transactional
    public Coupon setActive(Long id, boolean active) {
        Coupon coupon = find(id);
        coupon.setActive(active);
        return coupon;
    }

    /**
     * Only a coupon that never went through an order can be deleted. Orders keep the code as plain text and
     * canceling one gives the use back by code, so a used coupon must stay; deactivate it instead.
     */
    @Transactional
    public void delete(Long id) {
        Coupon coupon = find(id);
        if (coupon.getUsedCount() > 0) {
            throw new ConflictException("This coupon was already used in orders. Deactivate it instead of deleting");
        }
        couponRepository.delete(coupon); // carts pointing to it are set to null by the foreign key
    }

    private Coupon find(Long id) {
        return couponRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Coupon not found with id: " + id));
    }

    private void validateRules(DiscountType type, BigDecimal value, LocalDateTime startsAt, LocalDateTime expiresAt) {
        if (type == DiscountType.PERCENTAGE && value.compareTo(BigDecimal.valueOf(100)) > 0) {
            throw new BadRequestException("A percentage discount cannot be greater than 100");
        }
        if (startsAt != null && expiresAt != null && !expiresAt.isAfter(startsAt)) {
            throw new BadRequestException("The expiration date must be after the start date");
        }
    }

    private void apply(Coupon coupon, DiscountType type, BigDecimal value, BigDecimal minOrderValue,
                       LocalDateTime startsAt, LocalDateTime expiresAt, Integer maxUses) {
        coupon.setDiscountType(type);
        coupon.setDiscountValue(value);
        coupon.setMinOrderValue(minOrderValue == null ? BigDecimal.ZERO : minOrderValue);
        coupon.setStartsAt(startsAt);
        coupon.setExpiresAt(expiresAt);
        coupon.setMaxUses(maxUses);
    }
}
