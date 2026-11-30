package br.com.ecommerce.backend.security;

import jakarta.servlet.http.HttpServletRequest;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/**
 * Who is calling, for rate limiting. Behind a reverse proxy the socket address is the proxy's, so the real address
 * comes in a header, and a header is only believable if <b>your own proxy</b> sets it. Hence it is off by default:
 * {@code app.security.client-ip-header} names the header to trust (for example {@code X-Real-IP} behind our nginx).
 * For a list such as {@code X-Forwarded-For} the <b>last</b> entry is used, the one the nearest proxy appended;
 * the first entries are whatever the client chose to send.
 */
@Component
public class ClientIp {

    private final String header;

    public ClientIp(@Value("${app.security.client-ip-header:}") String header) {
        this.header = header == null ? "" : header.trim();
    }

    public String of(HttpServletRequest request) {
        if (!header.isEmpty()) {
            String value = request.getHeader(header);
            if (value != null && !value.isBlank()) {
                String[] parts = value.split(",");
                return parts[parts.length - 1].trim();
            }
        }
        return request.getRemoteAddr();
    }
}
