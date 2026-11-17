package br.com.ecommerce.backend.security;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.regex.Pattern;

/**
 * The secret that identifies a guest cart. The browser generates it (32 random bytes, base64url) and sends it in
 * the X-Cart-Token header. We only ever store its SHA-256, so a database leak does not hand out usable carts.
 */
public final class GuestTokens {

    public static final String HEADER = "X-Cart-Token";

    // 32 random bytes in base64url are 43 characters; accept a range, but never short, guessable values.
    private static final Pattern FORMAT = Pattern.compile("^[A-Za-z0-9_-]{32,128}$");

    private GuestTokens() {
    }

    public static boolean isValid(String token) {
        return token != null && FORMAT.matcher(token).matches();
    }

    public static String hash(String token) {
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256").digest(token.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(digest);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 is not available", e);
        }
    }
}
