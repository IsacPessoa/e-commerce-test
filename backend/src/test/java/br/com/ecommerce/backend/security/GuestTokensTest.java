package br.com.ecommerce.backend.security;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class GuestTokensTest {

    private static final String VALID = "abcdefghijklmnopqrstuvwxyzABCDEF_-0123456789";

    @Test
    void acceptsLongBase64UrlTokens() {
        assertThat(GuestTokens.isValid(VALID)).isTrue();
    }

    @Test
    void rejectsShortOrOddTokens() {
        assertThat(GuestTokens.isValid(null)).isFalse();
        assertThat(GuestTokens.isValid("")).isFalse();
        assertThat(GuestTokens.isValid("1")).isFalse();
        assertThat(GuestTokens.isValid("a".repeat(31))).isFalse();
        assertThat(GuestTokens.isValid("a".repeat(129))).isFalse();
        assertThat(GuestTokens.isValid(VALID + " ")).isFalse();
        assertThat(GuestTokens.isValid(VALID + "!")).isFalse();
        assertThat(GuestTokens.isValid("a".repeat(31) + "\n")).isFalse();
    }

    @Test
    void hashIsStableHexAndDoesNotContainTheToken() {
        String hash = GuestTokens.hash(VALID);

        assertThat(hash).hasSize(64).matches("[0-9a-f]{64}").isEqualTo(GuestTokens.hash(VALID));
        assertThat(hash).doesNotContain(VALID);
        assertThat(GuestTokens.hash(VALID + "x")).isNotEqualTo(hash);
    }
}
