package br.com.ecommerce.backend.client;

import br.com.ecommerce.backend.exception.InvalidWebhookException;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.List;

/**
 * Checks that a webhook really comes from Stripe. The header looks like {@code t=1700000000,v1=<hex>}, where
 * {@code v1} is HMAC-SHA256 of {@code "<t>.<raw body>"} with the endpoint's signing secret. Two things matter:
 * the comparison runs in constant time, and a timestamp older than five minutes is refused, so a captured request
 * cannot be replayed later.
 */
@Component
public class StripeSignature {

    private static final Duration TOLERANCE = Duration.ofMinutes(5);

    private final String secret;

    public StripeSignature(@Value("${app.payment.stripe.webhook-secret:}") String secret) {
        this.secret = secret;
    }

    public void verify(String payload, String header) {
        verify(payload, header, Instant.now());
    }

    void verify(String payload, String header, Instant now) {
        if (secret == null || secret.isBlank()) {
            throw new InvalidWebhookException("Webhook signing secret is not configured");
        }
        if (header == null || header.isBlank()) {
            throw new InvalidWebhookException("Missing signature");
        }

        long timestamp = -1;
        List<String> signatures = new ArrayList<>();
        for (String part : header.split(",")) {
            String[] pair = part.trim().split("=", 2);
            if (pair.length != 2) {
                continue;
            }
            if (pair[0].equals("t")) {
                try {
                    timestamp = Long.parseLong(pair[1]);
                } catch (NumberFormatException ex) {
                    throw new InvalidWebhookException("Malformed signature");
                }
            } else if (pair[0].equals("v1")) {
                signatures.add(pair[1]);
            }
        }
        if (timestamp < 0 || signatures.isEmpty()) {
            throw new InvalidWebhookException("Malformed signature");
        }

        if (Duration.between(Instant.ofEpochSecond(timestamp), now).abs().compareTo(TOLERANCE) > 0) {
            throw new InvalidWebhookException("Signature timestamp outside the tolerance");
        }

        byte[] expected = sign(timestamp + "." + payload);
        for (String candidate : signatures) {
            byte[] given;
            try {
                given = HexFormat.of().parseHex(candidate);
            } catch (IllegalArgumentException ex) {
                continue;
            }
            if (MessageDigest.isEqual(expected, given)) {
                return;
            }
        }
        throw new InvalidWebhookException("Invalid signature");
    }

    /** What Stripe would send for this payload; also used by the tests to build valid requests. */
    public String header(String payload, Instant at) {
        long t = at.getEpochSecond();
        return "t=" + t + ",v1=" + HexFormat.of().formatHex(sign(t + "." + payload));
    }

    private byte[] sign(String signedPayload) {
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(secret.getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
            return mac.doFinal(signedPayload.getBytes(StandardCharsets.UTF_8));
        } catch (GeneralSecurityException ex) {
            throw new IllegalStateException("HMAC-SHA256 is not available", ex);
        }
    }
}
