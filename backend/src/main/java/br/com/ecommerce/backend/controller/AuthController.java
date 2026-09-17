package br.com.ecommerce.backend.controller;

import br.com.ecommerce.backend.dto.LoginRequest;
import br.com.ecommerce.backend.dto.LoginResponse;
import br.com.ecommerce.backend.dto.RegisterRequest;
import br.com.ecommerce.backend.dto.UserResponse;
import br.com.ecommerce.backend.entity.User;
import br.com.ecommerce.backend.service.AuthService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/auth")
@RequiredArgsConstructor
public class AuthController {

    private final AuthService authService;

    @PostMapping("/register")
    public ResponseEntity<UserResponse> register(@Valid @RequestBody RegisterRequest request) {
        User user = authService.register(request);

        UserResponse response = new UserResponse(
                user.getId(), user.getName(), user.getEmail(), user.getCreatedAt());

        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }

    @PostMapping("/login")
    public LoginResponse login(@Valid @RequestBody LoginRequest request) {
        String token = authService.login(request);
        return new LoginResponse(token);
    }
}