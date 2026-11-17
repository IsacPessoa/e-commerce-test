package br.com.ecommerce.backend.controller;

import br.com.ecommerce.backend.dto.AdminOrderDetailResponse;
import br.com.ecommerce.backend.dto.AdminOrderSummaryResponse;
import br.com.ecommerce.backend.dto.OrderResponse;
import br.com.ecommerce.backend.dto.PageResponse;
import br.com.ecommerce.backend.dto.UpdateTrackingRequest;
import org.springframework.web.bind.annotation.PutMapping;
import br.com.ecommerce.backend.entity.OrderStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import br.com.ecommerce.backend.dto.UpdateOrderStatusRequest;
import br.com.ecommerce.backend.entity.User;
import br.com.ecommerce.backend.service.OrderService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/admin/orders")
@RequiredArgsConstructor
public class AdminOrderController {

    private final OrderService orderService;

    @GetMapping
    public PageResponse<AdminOrderSummaryResponse> list(@RequestParam(required = false) OrderStatus status,
                                                        @RequestParam(defaultValue = "0") int page,
                                                        @RequestParam(defaultValue = "20") int size) {
        return PageResponse.of(
                orderService.listAll(status, Math.max(page, 0), Math.min(Math.max(size, 1), 100)),
                AdminOrderSummaryResponse::from);
    }

    @GetMapping("/{id}")
    public AdminOrderDetailResponse get(@PathVariable Long id) {
        return AdminOrderDetailResponse.from(orderService.findAny(id));
    }

    @PostMapping("/{id}/status")
    public OrderResponse updateStatus(@AuthenticationPrincipal User admin,
                                      @PathVariable Long id,
                                      @Valid @RequestBody UpdateOrderStatusRequest request) {
        return OrderResponse.from(orderService.updateStatus(admin, id, request));
    }

    @PutMapping("/{id}/tracking")
    public OrderResponse updateTracking(@PathVariable Long id, @Valid @RequestBody UpdateTrackingRequest request) {
        return OrderResponse.from(orderService.updateTracking(id, request));
    }
}
