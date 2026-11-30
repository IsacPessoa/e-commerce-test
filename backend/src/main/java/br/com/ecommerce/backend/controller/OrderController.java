package br.com.ecommerce.backend.controller;

import br.com.ecommerce.backend.dto.OrderResponse;
import br.com.ecommerce.backend.dto.OrderSummaryResponse;
import br.com.ecommerce.backend.dto.PlaceOrderRequest;
import br.com.ecommerce.backend.entity.Order;
import br.com.ecommerce.backend.entity.User;
import br.com.ecommerce.backend.security.ClientIp;
import br.com.ecommerce.backend.security.RateLimits;
import br.com.ecommerce.backend.service.CartOwner;
import jakarta.servlet.http.HttpServletRequest;
import br.com.ecommerce.backend.service.OrderAccessTokens;
import br.com.ecommerce.backend.service.OrderService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/orders")
@RequiredArgsConstructor
public class OrderController {

    private final OrderService orderService;
    private final OrderAccessTokens accessTokens;
    private final RateLimits limits;
    private final ClientIp clientIp;

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public OrderResponse place(CartOwner owner, @Valid @RequestBody PlaceOrderRequest request, HttpServletRequest http) {
        if (!owner.isUser()) {
            limits.guestOrder(clientIp.of(http), request.guest() == null ? null : request.guest().email());
        }
        Order order = orderService.place(owner, request);
        OrderResponse response = OrderResponse.from(order);
        // A visitor has no account to find the order in later: hand over the link token, once, right here.
        return order.isGuest() ? response.withAccessToken(accessTokens.issue(order.getId())) : response;
    }

    @GetMapping
    public List<OrderSummaryResponse> list(@AuthenticationPrincipal User user) {
        return orderService.list(user).stream().map(OrderSummaryResponse::from).toList();
    }

    @GetMapping("/{id}")
    public OrderResponse get(@AuthenticationPrincipal User user, @PathVariable Long id) {
        return OrderResponse.from(orderService.findOwned(user, id));
    }

    @PostMapping("/{id}/cancel")
    public OrderResponse cancel(@AuthenticationPrincipal User user, @PathVariable Long id) {
        return OrderResponse.from(orderService.cancel(user, id));
    }
}
