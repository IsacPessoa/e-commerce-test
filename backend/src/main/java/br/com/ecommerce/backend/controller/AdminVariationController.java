package br.com.ecommerce.backend.controller;

import br.com.ecommerce.backend.dto.ProductVariationResponse;
import br.com.ecommerce.backend.dto.SetActiveRequest;
import br.com.ecommerce.backend.dto.StockAdjustmentRequest;
import br.com.ecommerce.backend.dto.StockMovementResponse;
import br.com.ecommerce.backend.dto.UpdateVariationRequest;
import br.com.ecommerce.backend.entity.User;
import br.com.ecommerce.backend.service.CatalogAdminService;
import jakarta.validation.Valid;
import br.com.ecommerce.backend.service.PricingService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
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
@RequestMapping("/api/admin/variations")
@RequiredArgsConstructor
public class AdminVariationController {

    private final CatalogAdminService catalogAdminService;
    private final PricingService pricingService;

    @PutMapping("/{id}")
    public ProductVariationResponse update(@PathVariable Long id,
                                           @Valid @RequestBody UpdateVariationRequest request) {
        return ProductVariationResponse.from(catalogAdminService.updateVariation(id, request), pricingService.current());
    }

    @PatchMapping("/{id}/active")
    public ProductVariationResponse setActive(@PathVariable Long id,
                                              @Valid @RequestBody SetActiveRequest request) {
        return ProductVariationResponse.from(
                catalogAdminService.setVariationActive(id, request.active()), pricingService.current());
    }

    @PostMapping("/{id}/stock-movements")
    @ResponseStatus(HttpStatus.CREATED)
    public StockMovementResponse adjustStock(@AuthenticationPrincipal User admin,
                                             @PathVariable Long id,
                                             @Valid @RequestBody StockAdjustmentRequest request) {
        return StockMovementResponse.from(catalogAdminService.adjustStock(id, request, admin));
    }

    @GetMapping("/{id}/stock-movements")
    public List<StockMovementResponse> movements(@PathVariable Long id) {
        return catalogAdminService.movements(id).stream().map(StockMovementResponse::from).toList();
    }
}
