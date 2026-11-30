package br.com.ecommerce.backend.controller;

import br.com.ecommerce.backend.dto.ForgotPasswordRequest;
import br.com.ecommerce.backend.dto.LoginRequest;
import br.com.ecommerce.backend.dto.LoginResponse;
import br.com.ecommerce.backend.dto.RegisterRequest;
import br.com.ecommerce.backend.dto.ResetPasswordRequest;
import br.com.ecommerce.backend.dto.UserResponse;
import br.com.ecommerce.backend.entity.User;
import br.com.ecommerce.backend.exception.InvalidCredentialsException;
import br.com.ecommerce.backend.security.ClientIp;
import br.com.ecommerce.backend.security.RateLimits;
import br.com.ecommerce.backend.service.AuthService;
import jakarta.servlet.http.HttpServletRequest;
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
    private final RateLimits limits;
    private final ClientIp clientIp;

    @PostMapping("/register")
    public ResponseEntity<UserResponse> register(@Valid @RequestBody RegisterRequest request, HttpServletRequest http) {
        limits.register(clientIp.of(http));
        User user = authService.register(request);

        UserResponse response = new UserResponse(
                user.getId(), user.getName(), user.getEmail(), user.getCreatedAt());

        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }

    @PostMapping("/login")
    public LoginResponse login(@Valid @RequestBody LoginRequest request, HttpServletRequest http) {
        String ip = clientIp.of(http);
        // Once an account is locked for this address, even the right password is refused until the window passes.
        limits.beforeLogin(ip, request.email());
        String token;
        try {
            token = authService.login(request);
        } catch (InvalidCredentialsException ex) {
            limits.loginFailed(ip, request.email());
            throw ex;
        }
        limits.loginSucceeded(ip, request.email());
        return new LoginResponse(token);
    }

    @PostMapping("/forgot-password")
    public ResponseEntity<Map<String, String>> forgotPassword(
            @Valid @RequestBody ForgotPasswordRequest request, HttpServletRequest http) {

        // Counted whether or not the e-mail exists, so the answer reveals nothing about who has an account.
        limits.forgotPassword(clientIp.of(http), request.email());
        authService.forgotPassword(request);

        return ResponseEntity.ok(Map.of(
                "message", "If the email exists, a reset link has been sent"));
    }

    @PostMapping("/reset-password")
    public ResponseEntity<Map<String, String>> resetPassword(
            @Valid @RequestBody ResetPasswordRequest request, HttpServletRequest http) {

        limits.resetPassword(clientIp.of(http));
        authService.resetPassword(request);

        return ResponseEntity.ok(Map.of("message", "Password updated successfully"));
    }
}