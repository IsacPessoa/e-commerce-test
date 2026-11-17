package br.com.ecommerce.backend.controller;

import br.com.ecommerce.backend.dto.CouponResponse;
import br.com.ecommerce.backend.dto.CreateCouponRequest;
import br.com.ecommerce.backend.dto.SetActiveRequest;
import br.com.ecommerce.backend.dto.UpdateCouponRequest;
import br.com.ecommerce.backend.service.CouponAdminService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/admin/coupons")
@RequiredArgsConstructor
public class AdminCouponController {

    private final CouponAdminService couponAdminService;

    @GetMapping
    public List<CouponResponse> list() {
        return couponAdminService.list().stream().map(CouponResponse::from).toList();
    }

    @GetMapping("/{id}")
    public CouponResponse get(@PathVariable Long id) {
        return CouponResponse.from(couponAdminService.get(id));
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public CouponResponse create(@Valid @RequestBody CreateCouponRequest request) {
        return CouponResponse.from(couponAdminService.create(request));
    }

    @PutMapping("/{id}")
    public CouponResponse update(@PathVariable Long id, @Valid @RequestBody UpdateCouponRequest request) {
        return CouponResponse.from(couponAdminService.update(id, request));
    }

    @PatchMapping("/{id}/active")
    public CouponResponse setActive(@PathVariable Long id, @Valid @RequestBody SetActiveRequest request) {
        return CouponResponse.from(couponAdminService.setActive(id, request.active()));
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable Long id) {
        couponAdminService.delete(id);
    }
}
