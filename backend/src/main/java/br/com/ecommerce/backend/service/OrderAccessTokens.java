package br.com.ecommerce.backend.service;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.util.Base64;
import java.util.Optional;

/**
 * The link that lets a visitor follow their order: {@code <orderId>.<signature>}, where the signature is an
 * HMAC-SHA256 of the id with a server secret. Nothing is stored, and the same link can be rebuilt for every
 * status e-mail. Without the secret nobody can produce a valid link for another order id.
 */
@Component
public class OrderAccessTokens {

    private static final String ALGORITHM = "HmacSHA256";

    private final byte[] secret;

    public OrderAccessTokens(@Value("${app.guest.order-link-secret}") String secret) {
        if (secret == null || secret.length() < 16) {
            throw new IllegalStateException("app.guest.order-link-secret must have at least 16 characters");
        }
        this.secret = secret.getBytes(StandardCharsets.UTF_8);
    }

    public String issue(Long orderId) {
        return orderId + "." + sign(orderId);
    }

    /** The order id if the token is authentic, empty otherwise (malformed, tampered or forged). */
    public Optional<Long> verify(String token) {
        if (token == null) {
            return Optional.empty();
        }
        int dot = token.indexOf('.');
        if (dot <= 0 || dot == token.length() - 1 || dot > 19) {
            return Optional.empty();
        }
        long id;
        try {
            id = Long.parseLong(token.substring(0, dot));
        } catch (NumberFormatException e) {
            return Optional.empty();
        }
        byte[] given = token.substring(dot + 1).getBytes(StandardCharsets.UTF_8);
        byte[] expected = sign(id).getBytes(StandardCharsets.UTF_8);
        // Constant-time comparison, so the signature cannot be guessed byte by byte from response times.
        return MessageDigest.isEqual(given, expected) ? Optional.of(id) : Optional.empty();
    }

    private String sign(long orderId) {
        try {
            Mac mac = Mac.getInstance(ALGORITHM);
            mac.init(new SecretKeySpec(secret, ALGORITHM));
            byte[] signature = mac.doFinal(("order-access:" + orderId).getBytes(StandardCharsets.UTF_8));
            return Base64.getUrlEncoder().withoutPadding().encodeToString(signature);
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException("Could not sign the order access token", e);
        }
    }
}
