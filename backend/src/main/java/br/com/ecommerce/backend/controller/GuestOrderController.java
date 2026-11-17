package br.com.ecommerce.backend.controller;

import br.com.ecommerce.backend.dto.OrderResponse;
import br.com.ecommerce.backend.service.OrderService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** Public: the signed link in the confirmation e-mail is the credential. */
@RestController
@RequestMapping("/api/orders/guest")
@RequiredArgsConstructor
public class GuestOrderController {

    private final OrderService orderService;

    @GetMapping("/{token}")
    public OrderResponse get(@PathVariable String token) {
        return OrderResponse.from(orderService.findByAccessToken(token));
    }

    @PostMapping("/{token}/cancel")
    public OrderResponse cancel(@PathVariable String token) {
        return OrderResponse.from(orderService.cancelByAccessToken(token));
    }
}
