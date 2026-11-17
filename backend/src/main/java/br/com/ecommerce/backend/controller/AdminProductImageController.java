package br.com.ecommerce.backend.controller;

import br.com.ecommerce.backend.dto.ImageResponse;
import br.com.ecommerce.backend.dto.ReorderImagesRequest;
import br.com.ecommerce.backend.service.ProductImageService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;

@RestController
@RequestMapping("/api/admin/products/{productId}/images")
@RequiredArgsConstructor
public class AdminProductImageController {

    private final ProductImageService productImageService;

    @PostMapping(consumes = "multipart/form-data")
    @ResponseStatus(HttpStatus.CREATED)
    public ImageResponse upload(@PathVariable Long productId,
                                @RequestParam("file") MultipartFile file,
                                @RequestParam(value = "alt", required = false) String alt) {
        return ImageResponse.from(productImageService.add(productId, file, alt));
    }

    @PutMapping("/order")
    public List<ImageResponse> reorder(@PathVariable Long productId,
                                       @Valid @RequestBody ReorderImagesRequest request) {
        return productImageService.reorder(productId, request.imageIds()).stream()
                .map(ImageResponse::from).toList();
    }

    @DeleteMapping("/{imageId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable Long productId, @PathVariable Long imageId) {
        productImageService.remove(productId, imageId);
    }
}
