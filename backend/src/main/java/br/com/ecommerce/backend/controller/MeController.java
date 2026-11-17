package br.com.ecommerce.backend.controller;

import br.com.ecommerce.backend.dto.MeResponse;
import br.com.ecommerce.backend.entity.User;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/me")
public class MeController {

    @GetMapping
    public MeResponse me(@AuthenticationPrincipal User user) {
        return MeResponse.from(user);
    }
}
