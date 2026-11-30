package br.com.ecommerce.backend.service;

import br.com.ecommerce.backend.dto.ForgotPasswordRequest;
import br.com.ecommerce.backend.dto.LoginRequest;
import br.com.ecommerce.backend.dto.RegisterRequest;
import br.com.ecommerce.backend.dto.ResetPasswordRequest;
import br.com.ecommerce.backend.entity.PasswordResetToken;
import br.com.ecommerce.backend.entity.Role;
import br.com.ecommerce.backend.entity.User;
import br.com.ecommerce.backend.exception.EmailAlreadyInUseException;
import br.com.ecommerce.backend.exception.InvalidCredentialsException;
import br.com.ecommerce.backend.exception.InvalidTokenException;
import br.com.ecommerce.backend.repository.PasswordResetTokenRepository;
import br.com.ecommerce.backend.repository.UserRepository;
import jakarta.annotation.PostConstruct;
import lombok.RequiredArgsConstructor;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class AuthService {

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;
    private final PasswordResetTokenRepository passwordResetTokenRepository;
    private final EmailService emailService;

    public User register(RegisterRequest request) {
        if (userRepository.existsByEmail(request.email())) {
            throw new EmailAlreadyInUseException("Email already in use: " + request.email());
        }

        User user = new User();
        user.setName(request.name());
        user.setEmail(request.email());
        user.setPasswordHash(passwordEncoder.encode(request.password()));
        user.setRole(Role.CUSTOMER);
        user.setCreatedAt(LocalDateTime.now());

        return userRepository.save(user);
    }

    /** A real BCrypt hash of nothing in particular, so an unknown e-mail costs the same time as a wrong password. */
    private String dummyHash;

    @PostConstruct
    void createDummyHash() {
        dummyHash = passwordEncoder.encode(UUID.randomUUID().toString());
    }

    public String login(LoginRequest request) {
        User user = userRepository.findByEmail(request.email()).orElse(null);
        if (user == null) {
            // Without this the answer arrives much faster for unknown e-mails (no hashing), which tells an attacker
            // which addresses have an account even though both cases return the same message.
            passwordEncoder.matches(request.password(), dummyHash);
            throw new InvalidCredentialsException("Invalid email or password");
        }

        if (!passwordEncoder.matches(request.password(), user.getPasswordHash())) {
            throw new InvalidCredentialsException("Invalid email or password");
        }

        return jwtService.generateToken(user.getEmail());
    }

    public void forgotPassword(ForgotPasswordRequest request) {
        userRepository.findByEmail(request.email()).ifPresent(user -> {
            PasswordResetToken resetToken = new PasswordResetToken();
            resetToken.setToken(UUID.randomUUID().toString());
            resetToken.setExpiresAt(LocalDateTime.now().plusHours(1));
            resetToken.setUsed(false);
            resetToken.setUser(user);

            passwordResetTokenRepository.save(resetToken);
            emailService.sendPasswordResetEmail(user.getEmail(), resetToken.getToken());
        });
    }

    @Transactional
    public void resetPassword(ResetPasswordRequest request) {
        PasswordResetToken resetToken = passwordResetTokenRepository.findByToken(request.token())
                .orElseThrow(() -> new InvalidTokenException("Invalid or expired token"));

        if (resetToken.getUsed() || resetToken.getExpiresAt().isBefore(LocalDateTime.now())) {
            throw new InvalidTokenException("Invalid or expired token");
        }

        User user = resetToken.getUser();
        user.setPasswordHash(passwordEncoder.encode(request.newPassword()));
        resetToken.setUsed(true);

        userRepository.save(user);
        passwordResetTokenRepository.save(resetToken);
    }
}