package br.com.ecommerce.backend.controller;

import br.com.ecommerce.backend.dto.PromotionRequest;
import br.com.ecommerce.backend.dto.PromotionResponse;
import br.com.ecommerce.backend.dto.SetActiveRequest;
import br.com.ecommerce.backend.service.PromotionAdminService;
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
@RequestMapping("/api/admin/promotions")
@RequiredArgsConstructor
public class AdminPromotionController {

    private final PromotionAdminService promotionAdminService;

    @GetMapping
    public List<PromotionResponse> list() {
        return promotionAdminService.list().stream().map(PromotionResponse::from).toList();
    }

    @GetMapping("/{id}")
    public PromotionResponse get(@PathVariable Long id) {
        return PromotionResponse.from(promotionAdminService.get(id));
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public PromotionResponse create(@Valid @RequestBody PromotionRequest request) {
        return PromotionResponse.from(promotionAdminService.create(request));
    }

    @PutMapping("/{id}")
    public PromotionResponse update(@PathVariable Long id, @Valid @RequestBody PromotionRequest request) {
        return PromotionResponse.from(promotionAdminService.update(id, request));
    }

    @PatchMapping("/{id}/active")
    public PromotionResponse setActive(@PathVariable Long id, @Valid @RequestBody SetActiveRequest request) {
        return PromotionResponse.from(promotionAdminService.setActive(id, request.active()));
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable Long id) {
        promotionAdminService.delete(id);
    }
}
