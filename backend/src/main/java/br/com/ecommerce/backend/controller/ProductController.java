package br.com.ecommerce.backend.controller;

import br.com.ecommerce.backend.dto.CreateProductRequest;
import br.com.ecommerce.backend.dto.ProductResponse;
import br.com.ecommerce.backend.dto.ProductVariationResponse;
import br.com.ecommerce.backend.entity.Product;
import br.com.ecommerce.backend.entity.ProductVariation;
import br.com.ecommerce.backend.service.ProductService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDateTime;
import java.util.List;

@RestController
@RequestMapping("/api/products")
@RequiredArgsConstructor
public class ProductController {

    private final ProductService productService;

    @PostMapping
    public ResponseEntity<ProductResponse> create(@Valid @RequestBody CreateProductRequest request) {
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

        Product saved = productService.create(product);
        return ResponseEntity.status(HttpStatus.CREATED).body(toResponse(saved));
    }

    @GetMapping
    public List<ProductResponse> getAll() {
        return productService.getAllProducts().stream()
                .map(this::toResponse)
                .toList();
    }

    @GetMapping("/{id}")
    public ProductResponse getById(@PathVariable Long id) {
        return toResponse(productService.getProductById(id));
    }

    private ProductResponse toResponse(Product product) {
        List<ProductVariationResponse> variations = product.getVariations().stream()
                .map(v -> new ProductVariationResponse(
                        v.getId(), v.getSku(), v.getSize(), v.getColor(),
                        v.getPrice(), v.getStockQuantity(), v.getActive()))
                .toList();

        return new ProductResponse(
                product.getId(), product.getName(), product.getDescription(), product.getCategory(),
                product.getBasePrice(), product.getActive(), product.getCreatedAt(), variations);
    }

}
