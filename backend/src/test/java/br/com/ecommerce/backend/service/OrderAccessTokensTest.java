package br.com.ecommerce.backend.service;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class OrderAccessTokensTest {

    private final OrderAccessTokens tokens = new OrderAccessTokens("test-secret-with-enough-length");

    @Test
    void roundTrip() {
        String token = tokens.issue(42L);

        assertThat(token).startsWith("42.");
        assertThat(tokens.verify(token)).contains(42L);
    }

    @Test
    void sameOrderGivesSameLinkSoEveryEmailCanCarryIt() {
        assertThat(tokens.issue(7L)).isEqualTo(tokens.issue(7L));
        assertThat(tokens.issue(7L)).isNotEqualTo(tokens.issue(8L));
    }

    @Test
    void cannotSwitchToAnotherOrderKeepingTheSignature() {
        String signature = tokens.issue(42L).substring(3);

        assertThat(tokens.verify("43." + signature)).isEmpty();
        assertThat(tokens.verify("1." + signature)).isEmpty();
    }

    @Test
    void rejectsTamperedAndMalformedTokens() {
        String token = tokens.issue(42L);

        assertThat(tokens.verify(token + "x")).isEmpty();
        assertThat(tokens.verify(token.substring(0, token.length() - 1))).isEmpty();
        assertThat(tokens.verify("42.")).isEmpty();
        assertThat(tokens.verify(".abc")).isEmpty();
        assertThat(tokens.verify("42")).isEmpty();
        assertThat(tokens.verify("abc.def")).isEmpty();
        assertThat(tokens.verify("-5." + tokens.issue(5L).substring(2))).isEmpty();
        assertThat(tokens.verify("99999999999999999999.abc")).isEmpty();
        assertThat(tokens.verify("")).isEmpty();
        assertThat(tokens.verify(null)).isEmpty();
    }

    @Test
    void aTokenFromAnotherSecretIsNotAccepted() {
        OrderAccessTokens other = new OrderAccessTokens("a-completely-different-secret");

        assertThat(tokens.verify(other.issue(42L))).isEmpty();
    }

    @Test
    void refusesAWeakSecret() {
        assertThatThrownBy(() -> new OrderAccessTokens("short")).isInstanceOf(IllegalStateException.class);
        assertThatThrownBy(() -> new OrderAccessTokens(null)).isInstanceOf(IllegalStateException.class);
    }
}
