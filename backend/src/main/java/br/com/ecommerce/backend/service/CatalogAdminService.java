package br.com.ecommerce.backend.service;

import br.com.ecommerce.backend.dto.CreateProductRequest;
import br.com.ecommerce.backend.dto.CreateProductVariationRequest;
import br.com.ecommerce.backend.dto.StockAdjustmentRequest;
import br.com.ecommerce.backend.dto.UpdateProductRequest;
import br.com.ecommerce.backend.dto.UpdateVariationRequest;
import br.com.ecommerce.backend.entity.Product;
import br.com.ecommerce.backend.entity.ProductVariation;
import br.com.ecommerce.backend.entity.StockMovement;
import br.com.ecommerce.backend.entity.User;
import br.com.ecommerce.backend.exception.BadRequestException;
import br.com.ecommerce.backend.exception.DuplicateSkuException;
import br.com.ecommerce.backend.exception.ResourceNotFoundException;
import br.com.ecommerce.backend.repository.ProductRepository;
import br.com.ecommerce.backend.repository.ProductVariationRepository;
import br.com.ecommerce.backend.repository.StockMovementRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

@Service
@RequiredArgsConstructor
public class CatalogAdminService {

    private final ProductRepository productRepository;
    private final ProductVariationRepository variationRepository;
    private final StockMovementRepository movementRepository;
    private final StockService stockService;

    @Transactional(readOnly = true)
    public List<Product> list() {
        return productRepository.findAllByOrderByIdAsc();
    }

    @Transactional(readOnly = true)
    public Product get(Long id) {
        return findProduct(id);
    }

    @Transactional
    public Product create(CreateProductRequest request, User actor) {
        Set<String> skus = new HashSet<>();
        for (CreateProductVariationRequest v : request.variations()) {
            String sku = normalizeSku(v.sku());
            if (!skus.add(sku) || variationRepository.existsBySku(sku)) {
                throw new DuplicateSkuException(sku);
            }
        }

        Product product = new Product();
        product.setName(request.name().trim());
        product.setDescription(request.description());
        product.setCategory(request.category());
        product.setBasePrice(request.basePrice());
        product.setActive(true);
        product.setCreatedAt(LocalDateTime.now());

        request.variations().forEach(v -> product.addVariation(newVariation(v)));

        Product saved = productRepository.save(product);
        saved.getVariations().forEach(v -> stockService.recordInitialBalance(v, actor));
        return saved;
    }

    @Transactional
    public Product update(Long id, UpdateProductRequest request) {
        Product product = findProduct(id);
        product.setName(request.name().trim());
        product.setDescription(request.description());
        product.setCategory(request.category());
        product.setBasePrice(request.basePrice());
        return product;
    }

    @Transactional
    public Product setActive(Long id, boolean active) {
        Product product = findProduct(id);
        product.setActive(active);
        return product;
    }

    @Transactional
    public ProductVariation addVariation(Long productId, CreateProductVariationRequest request, User actor) {
        Product product = findProduct(productId);

        String sku = normalizeSku(request.sku());
        if (variationRepository.existsBySku(sku)) {
            throw new DuplicateSkuException(sku);
        }

        ProductVariation variation = newVariation(request);
        product.addVariation(variation);
        variationRepository.saveAndFlush(variation);

        stockService.recordInitialBalance(variation, actor);
        return variation;
    }

    @Transactional
    public ProductVariation updateVariation(Long id, UpdateVariationRequest request) {
        ProductVariation variation = findVariation(id);

        String sku = normalizeSku(request.sku());
        variationRepository.findBySku(sku)
                .filter(other -> !other.getId().equals(id))
                .ifPresent(other -> {
                    throw new DuplicateSkuException(sku);
                });

        variation.setSku(sku);
        variation.setSize(request.size());
        variation.setColor(request.color());
        variation.setPrice(request.price());
        return variation;
    }

    @Transactional
    public ProductVariation setVariationActive(Long id, boolean active) {
        ProductVariation variation = findVariation(id);
        variation.setActive(active);
        return variation;
    }

    @Transactional
    public StockMovement adjustStock(Long variationId, StockAdjustmentRequest request, User actor) {
        if (!request.reason().isManual()) {
            throw new BadRequestException(
                    "Reason " + request.reason() + " is set by the system, use RESTOCK, LOSS or CORRECTION");
        }

        ProductVariation variation = findVariation(variationId);
        return stockService.apply(variation, request.delta(), request.reason(), request.note(), null, actor);
    }

    @Transactional(readOnly = true)
    public List<StockMovement> movements(Long variationId) {
        findVariation(variationId);
        return movementRepository.findTop100ByProductVariationIdOrderByIdDesc(variationId);
    }

    private ProductVariation newVariation(CreateProductVariationRequest request) {
        ProductVariation variation = new ProductVariation();
        variation.setSku(normalizeSku(request.sku()));
        variation.setSize(request.size());
        variation.setColor(request.color());
        variation.setPrice(request.price());
        variation.setStockQuantity(request.stockQuantity());
        variation.setActive(true);
        return variation;
    }

    private String normalizeSku(String sku) {
        return sku.trim().toUpperCase();
    }

    private Product findProduct(Long id) {
        return productRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Product not found with id: " + id));
    }

    private ProductVariation findVariation(Long id) {
        return variationRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Product variation not found with id: " + id));
    }
}
