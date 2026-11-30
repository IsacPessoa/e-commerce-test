package br.com.ecommerce.backend.security;

import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;

import static org.assertj.core.api.Assertions.assertThat;

class ClientIpTest {

    private static MockHttpServletRequest request(String header, String value) {
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.setRemoteAddr("10.0.0.7");
        if (header != null) {
            request.addHeader(header, value);
        }
        return request;
    }

    @Test
    void usesTheSocketAddressUnlessAHeaderIsTrusted() {
        // Without trust configured a client could pick the address it is counted under just by sending a header.
        assertThat(new ClientIp("").of(request("X-Forwarded-For", "1.2.3.4"))).isEqualTo("10.0.0.7");
    }

    @Test
    void usesTheTrustedHeader() {
        assertThat(new ClientIp("X-Real-IP").of(request("X-Real-IP", "203.0.113.9"))).isEqualTo("203.0.113.9");
    }

    @Test
    void ofAListTakesTheLastEntryBecauseTheFirstOnesAreChosenByTheClient() {
        assertThat(new ClientIp("X-Forwarded-For").of(request("X-Forwarded-For", "6.6.6.6, 198.51.100.2")))
                .isEqualTo("198.51.100.2");
    }

    @Test
    void fallsBackToTheSocketWhenTheTrustedHeaderIsMissingOrBlank() {
        assertThat(new ClientIp("X-Real-IP").of(request(null, null))).isEqualTo("10.0.0.7");
        assertThat(new ClientIp("X-Real-IP").of(request("X-Real-IP", "  "))).isEqualTo("10.0.0.7");
    }
}
