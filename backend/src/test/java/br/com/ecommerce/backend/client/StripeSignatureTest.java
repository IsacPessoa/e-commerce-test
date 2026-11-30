package br.com.ecommerce.backend.client;

import br.com.ecommerce.backend.exception.InvalidWebhookException;
import org.junit.jupiter.api.Test;

import java.time.Instant;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class StripeSignatureTest {

    private static final String SECRET = "whsec_test_secret";
    private static final String PAYLOAD = "{\"id\":\"evt_1\",\"type\":\"payment_intent.succeeded\"}";
    private static final Instant NOW = Instant.parse("2026-11-30T12:00:00Z");

    private final StripeSignature signature = new StripeSignature(SECRET);

    @Test
    void acceptsAHeaderSignedWithTheSecret() {
        String header = signature.header(PAYLOAD, NOW);

        assertThatCode(() -> signature.verify(PAYLOAD, header, NOW)).doesNotThrowAnyException();
    }

    @Test
    void acceptsWhenOneOfSeveralSignaturesMatches() {
        // Stripe sends more than one v1 while a secret is being rotated.
        String header = signature.header(PAYLOAD, NOW) + ",v1=" + "00".repeat(32);

        assertThatCode(() -> signature.verify(PAYLOAD, header, NOW)).doesNotThrowAnyException();
    }

    @Test
    void rejectsAnAlteredBody() {
        String header = signature.header(PAYLOAD, NOW);

        assertThatThrownBy(() -> signature.verify(PAYLOAD.replace("evt_1", "evt_2"), header, NOW))
                .isInstanceOf(InvalidWebhookException.class).hasMessage("Invalid signature");
    }

    @Test
    void rejectsASignatureMadeWithAnotherSecret() {
        String header = new StripeSignature("whsec_other").header(PAYLOAD, NOW);

        assertThatThrownBy(() -> signature.verify(PAYLOAD, header, NOW)).isInstanceOf(InvalidWebhookException.class);
    }

    @Test
    void rejectsAReplayedOldRequest() {
        String header = signature.header(PAYLOAD, NOW.minusSeconds(6 * 60));

        assertThatThrownBy(() -> signature.verify(PAYLOAD, header, NOW))
                .isInstanceOf(InvalidWebhookException.class).hasMessageContaining("tolerance");
    }

    @Test
    void toleratesSmallClockDifferences() {
        String header = signature.header(PAYLOAD, NOW.minusSeconds(4 * 60));

        assertThatCode(() -> signature.verify(PAYLOAD, header, NOW)).doesNotThrowAnyException();
    }

    @Test
    void rejectsMissingOrMalformedHeaders() {
        assertThatThrownBy(() -> signature.verify(PAYLOAD, null, NOW)).isInstanceOf(InvalidWebhookException.class);
        assertThatThrownBy(() -> signature.verify(PAYLOAD, "", NOW)).isInstanceOf(InvalidWebhookException.class);
        assertThatThrownBy(() -> signature.verify(PAYLOAD, "garbage", NOW)).isInstanceOf(InvalidWebhookException.class);
        assertThatThrownBy(() -> signature.verify(PAYLOAD, "t=abc,v1=00", NOW)).isInstanceOf(InvalidWebhookException.class);
        assertThatThrownBy(() -> signature.verify(PAYLOAD, "t=" + NOW.getEpochSecond(), NOW))
                .isInstanceOf(InvalidWebhookException.class);
        assertThatThrownBy(() -> signature.verify(PAYLOAD, "t=" + NOW.getEpochSecond() + ",v1=not-hex", NOW))
                .isInstanceOf(InvalidWebhookException.class);
    }

    @Test
    void refusesEverythingWhenNoSecretIsConfigured() {
        StripeSignature unconfigured = new StripeSignature("");

        assertThatThrownBy(() -> unconfigured.verify(PAYLOAD, signature.header(PAYLOAD, NOW), NOW))
                .isInstanceOf(InvalidWebhookException.class).hasMessageContaining("not configured");
    }
}
