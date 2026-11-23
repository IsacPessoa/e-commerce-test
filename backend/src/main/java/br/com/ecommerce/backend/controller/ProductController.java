package br.com.ecommerce.backend.controller;

import br.com.ecommerce.backend.dto.ProductResponse;
import br.com.ecommerce.backend.service.Pricing;
import br.com.ecommerce.backend.service.PricingService;
import br.com.ecommerce.backend.service.ProductService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/products")
@RequiredArgsConstructor
public class ProductController {

    private final ProductService productService;
    private final PricingService pricingService;

    @GetMapping
    public List<ProductResponse> getAll() {
        Pricing pricing = pricingService.current();
        return productService.getAllProducts().stream()
                .map(p -> ProductResponse.fromPublic(p, pricing))
                .toList();
    }

    @GetMapping("/{id}")
    public ProductResponse getById(@PathVariable Long id) {
        return ProductResponse.fromPublic(productService.getProductById(id), pricingService.current());
    }
}
