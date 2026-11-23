package br.com.ecommerce.backend.controller;

import br.com.ecommerce.backend.dto.CreateProductRequest;
import br.com.ecommerce.backend.dto.CreateProductVariationRequest;
import br.com.ecommerce.backend.dto.ProductResponse;
import br.com.ecommerce.backend.dto.ProductVariationResponse;
import br.com.ecommerce.backend.dto.SetActiveRequest;
import br.com.ecommerce.backend.dto.UpdateProductRequest;
import br.com.ecommerce.backend.entity.User;
import br.com.ecommerce.backend.service.CatalogAdminService;
import br.com.ecommerce.backend.service.Pricing;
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
@RequestMapping("/api/admin/products")
@RequiredArgsConstructor
public class AdminProductController {

    private final CatalogAdminService catalogAdminService;
    private final PricingService pricingService;

    @GetMapping
    public List<ProductResponse> list() {
        Pricing pricing = pricingService.current();
        return catalogAdminService.list().stream().map(p -> ProductResponse.from(p, pricing)).toList();
    }

    @GetMapping("/{id}")
    public ProductResponse get(@PathVariable Long id) {
        return ProductResponse.from(catalogAdminService.get(id), pricingService.current());
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public ProductResponse create(@AuthenticationPrincipal User admin,
                                  @Valid @RequestBody CreateProductRequest request) {
        return ProductResponse.from(catalogAdminService.create(request, admin), pricingService.current());
    }

    @PutMapping("/{id}")
    public ProductResponse update(@PathVariable Long id, @Valid @RequestBody UpdateProductRequest request) {
        return ProductResponse.from(catalogAdminService.update(id, request), pricingService.current());
    }

    @PatchMapping("/{id}/active")
    public ProductResponse setActive(@PathVariable Long id, @Valid @RequestBody SetActiveRequest request) {
        return ProductResponse.from(catalogAdminService.setActive(id, request.active()), pricingService.current());
    }

    @PostMapping("/{id}/variations")
    @ResponseStatus(HttpStatus.CREATED)
    public ProductVariationResponse addVariation(@AuthenticationPrincipal User admin,
                                                 @PathVariable Long id,
                                                 @Valid @RequestBody CreateProductVariationRequest request) {
        return ProductVariationResponse.from(catalogAdminService.addVariation(id, request, admin), pricingService.current());
    }
}
