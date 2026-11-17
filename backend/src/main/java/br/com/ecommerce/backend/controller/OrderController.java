package br.com.ecommerce.backend.controller;

import br.com.ecommerce.backend.dto.OrderResponse;
import br.com.ecommerce.backend.dto.PlaceOrderRequest;
import br.com.ecommerce.backend.entity.User;
import br.com.ecommerce.backend.service.OrderService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/orders")
@RequiredArgsConstructor
public class OrderController {

    private final OrderService orderService;

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public OrderResponse place(@AuthenticationPrincipal User user,
                               @Valid @RequestBody PlaceOrderRequest request) {
        return OrderResponse.from(orderService.place(user, request));
    }
}
