package br.com.ecommerce.backend.service;

import br.com.ecommerce.backend.dto.LoginRequest;
import br.com.ecommerce.backend.entity.User;
import br.com.ecommerce.backend.exception.InvalidCredentialsException;
import br.com.ecommerce.backend.repository.PasswordResetTokenRepository;
import br.com.ecommerce.backend.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class AuthServiceTest {

    private final UserRepository users = mock(UserRepository.class);
    private final PasswordEncoder encoder = mock(PasswordEncoder.class);
    private final JwtService jwt = mock(JwtService.class);
    private AuthService service;

    @BeforeEach
    void setUp() {
        when(encoder.encode(anyString())).thenReturn("$2a$10$dummy");
        service = new AuthService(users, encoder, jwt, mock(PasswordResetTokenRepository.class), mock(EmailService.class));
        service.createDummyHash();
    }

    @Test
    void anUnknownEmailStillPaysForAPasswordCheck() {
        // Hashing is the slow part of a login. If it were skipped for unknown e-mails, how long the answer takes
        // would tell an attacker which addresses have an account, even though the message is the same.
        when(users.findByEmail("nobody@example.com")).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.login(new LoginRequest("nobody@example.com", "whatever-password")))
                .isInstanceOf(InvalidCredentialsException.class).hasMessage("Invalid email or password");

        verify(encoder).matches(eq("whatever-password"), eq("$2a$10$dummy"));
    }

    @Test
    void aWrongPasswordGivesTheSameMessage() {
        User user = new User();
        user.setEmail("someone@example.com");
        user.setPasswordHash("$2a$10$real");
        when(users.findByEmail("someone@example.com")).thenReturn(Optional.of(user));
        when(encoder.matches("wrong", "$2a$10$real")).thenReturn(false);

        assertThatThrownBy(() -> service.login(new LoginRequest("someone@example.com", "wrong")))
                .isInstanceOf(InvalidCredentialsException.class).hasMessage("Invalid email or password");
    }

    @Test
    void theRightPasswordGivesAToken() {
        User user = new User();
        user.setEmail("someone@example.com");
        user.setPasswordHash("$2a$10$real");
        when(users.findByEmail("someone@example.com")).thenReturn(Optional.of(user));
        when(encoder.matches("right", "$2a$10$real")).thenReturn(true);
        when(jwt.generateToken("someone@example.com")).thenReturn("token");

        assertThat(service.login(new LoginRequest("someone@example.com", "right"))).isEqualTo("token");
        verify(encoder, never()).matches(anyString(), eq("$2a$10$dummy"));
    }
}
