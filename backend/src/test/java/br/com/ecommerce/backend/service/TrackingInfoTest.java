package br.com.ecommerce.backend.service;

import br.com.ecommerce.backend.exception.BadRequestException;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class TrackingInfoTest {

    private static final String TEMPLATE = "https://rastreio.example/?objetos={code}";

    private TrackingInfo of(String carrier, String code, String url) {
        return TrackingInfo.of(carrier, code, url, TEMPLATE);
    }

    @Test
    void correiosCodeIsNormalizedAndGetsTheDefaultLink() {
        TrackingInfo info = of(" Correios ", " aa 123456789 br ", null);

        assertThat(info.carrier()).isEqualTo("Correios");
        assertThat(info.code()).isEqualTo("AA123456789BR");
        assertThat(info.url()).isEqualTo("https://rastreio.example/?objetos=AA123456789BR");
    }

    @Test
    void correiosCodeMustHaveTheS10Format() {
        for (String bad : new String[]{"123456789", "AA12345678BR", "AA123456789B", "A1123456789BR", "AA123456789BRX"}) {
            assertThatThrownBy(() -> of("CORREIOS", bad, null)).isInstanceOf(BadRequestException.class);
        }
    }

    @Test
    void anotherCarrierAcceptsAGenericCodeAndNoLink() {
        TrackingInfo info = of("Jadlog", "10 0412345678-9", null);

        assertThat(info.code()).isEqualTo("100412345678-9");
        assertThat(info.url()).isNull();
    }

    @Test
    void anExplicitLinkWinsOverTheDefault() {
        assertThat(of("Correios", "AA123456789BR", "https://exemplo.com/rastreio/AA123456789BR").url())
                .isEqualTo("https://exemplo.com/rastreio/AA123456789BR");
    }

    @Test
    void onlyWebLinksAreAccepted() {
        for (String bad : new String[]{"javascript:alert(1)", "data:text/html,<script>1</script>", "ftp://x.com/a",
                "//evil.com/x", "/relative/path", "https://", "http://exa mple.com", "file:///etc/passwd",
                "https://" + "a".repeat(600) + ".com"}) {
            assertThatThrownBy(() -> of("Jadlog", "ABCDE12345", bad))
                    .as(bad).isInstanceOf(BadRequestException.class);
        }
    }

    @Test
    void requiresCarrierAndCode() {
        assertThatThrownBy(() -> of(null, "AA123456789BR", null)).isInstanceOf(BadRequestException.class);
        assertThatThrownBy(() -> of(" ", "AA123456789BR", null)).isInstanceOf(BadRequestException.class);
        assertThatThrownBy(() -> of("Correios", null, null)).isInstanceOf(BadRequestException.class);
        assertThatThrownBy(() -> of("Correios", "   ", null)).isInstanceOf(BadRequestException.class);
        assertThatThrownBy(() -> of("X", "ABCDE12345", null)).isInstanceOf(BadRequestException.class);
        assertThatThrownBy(() -> of("Jadlog", "AB", null)).isInstanceOf(BadRequestException.class);
        assertThatThrownBy(() -> of("Jadlog", "ABC DE<script>", null)).isInstanceOf(BadRequestException.class);
    }
}
