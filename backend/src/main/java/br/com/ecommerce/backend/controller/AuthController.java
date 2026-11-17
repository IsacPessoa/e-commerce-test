package br.com.ecommerce.backend.controller;

import br.com.ecommerce.backend.dto.ForgotPasswordRequest;
import br.com.ecommerce.backend.dto.LoginRequest;
import br.com.ecommerce.backend.dto.LoginResponse;
import br.com.ecommerce.backend.dto.RegisterRequest;
import br.com.ecommerce.backend.dto.ResetPasswordRequest;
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

import java.util.Map;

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

    @PostMapping("/forgot-password")
    public ResponseEntity<Map<String, String>> forgotPassword(
            @Valid @RequestBody ForgotPasswordRequest request) {

        authService.forgotPassword(request);

        return ResponseEntity.ok(Map.of(
                "message", "If the email exists, a reset link has been sent"));
    }

    @PostMapping("/reset-password")
    public ResponseEntity<Map<String, String>> resetPassword(
            @Valid @RequestBody ResetPasswordRequest request) {

        authService.resetPassword(request);

        return ResponseEntity.ok(Map.of("message", "Password updated successfully"));
    }
}