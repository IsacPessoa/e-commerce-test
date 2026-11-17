package br.com.ecommerce.backend.controller;

import br.com.ecommerce.backend.dto.CreateProductRequest;
import br.com.ecommerce.backend.dto.ProductResponse;
import br.com.ecommerce.backend.entity.Product;
import br.com.ecommerce.backend.entity.ProductVariation;
import br.com.ecommerce.backend.service.ProductService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDateTime;

@RestController
@RequestMapping("/api/admin/products")
@RequiredArgsConstructor
public class AdminProductController {

    private final ProductService productService;

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public ProductResponse create(@Valid @RequestBody CreateProductRequest request) {
        Product product = new Product();
        product.setName(request.name());
        product.setDescription(request.description());
        product.setCategory(request.category());
        product.setBasePrice(request.basePrice());
        product.setActive(true);
        product.setCreatedAt(LocalDateTime.now());

        request.variations().forEach(v -> {
            ProductVariation variation = new ProductVariation();
            variation.setSku(v.sku());
            variation.setSize(v.size());
            variation.setColor(v.color());
            variation.setPrice(v.price());
            variation.setStockQuantity(v.stockQuantity());
            variation.setActive(true);
            product.addVariation(variation);
        });

        return ProductResponse.from(productService.create(product));
    }
}
