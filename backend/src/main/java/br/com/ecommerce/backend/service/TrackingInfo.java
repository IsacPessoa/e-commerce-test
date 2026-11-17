package br.com.ecommerce.backend.service;

import br.com.ecommerce.backend.exception.BadRequestException;

import java.net.URI;
import java.util.regex.Pattern;

/**
 * Validated shipment data of an order: who carries it, the tracking code and where the customer can follow it.
 * Everything the admin types goes through here, because the customer sees it (and clicks the link).
 */
public record TrackingInfo(String carrier, String code, String url) {

    // Correios use the international S10 format: 2 letters, 9 digits, 2 letters (e.g. AA123456789BR).
    private static final Pattern CORREIOS_CODE = Pattern.compile("^[A-Z]{2}\\d{9}[A-Z]{2}$");
    private static final Pattern GENERIC_CODE = Pattern.compile("^[A-Z0-9._-]{5,50}$");
    private static final int MAX_URL = 500;

    /**
     * @param correiosUrlTemplate used when the carrier is Correios and no link was typed; {code} is replaced
     */
    public static TrackingInfo of(String carrier, String code, String url, String correiosUrlTemplate) {
        if (carrier == null || carrier.isBlank() || code == null || code.isBlank()) {
            throw new BadRequestException("Carrier and tracking code are required");
        }

        String normalizedCarrier = carrier.trim();
        if (normalizedCarrier.length() < 2 || normalizedCarrier.length() > 50) {
            throw new BadRequestException("Carrier must have 2 to 50 characters");
        }

        // People paste codes with spaces or in lower case.
        String normalizedCode = code.replaceAll("\\s+", "").toUpperCase();
        boolean correios = isCorreios(normalizedCarrier);
        if (correios && !CORREIOS_CODE.matcher(normalizedCode).matches()) {
            throw new BadRequestException("Correios tracking codes look like AA123456789BR");
        }
        if (!correios && !GENERIC_CODE.matcher(normalizedCode).matches()) {
            throw new BadRequestException(
                    "Tracking code must have 5 to 50 characters: letters, digits, '.', '-' or '_'");
        }

        String normalizedUrl = url == null || url.isBlank() ? null : validUrl(url.trim());
        if (normalizedUrl == null && correios) {
            normalizedUrl = correiosUrlTemplate.replace("{code}", normalizedCode);
        }

        return new TrackingInfo(normalizedCarrier, normalizedCode, normalizedUrl);
    }

    private static boolean isCorreios(String carrier) {
        return carrier.equalsIgnoreCase("correios");
    }

    /** Only plain http(s) links: the customer clicks this, so "javascript:" and friends must never get in. */
    private static String validUrl(String url) {
        if (url.length() > MAX_URL) {
            throw new BadRequestException("Tracking link is too long");
        }
        try {
            URI uri = URI.create(url);
            String scheme = uri.getScheme();
            boolean web = "http".equalsIgnoreCase(scheme) || "https".equalsIgnoreCase(scheme);
            if (!web || uri.getHost() == null) {
                throw new BadRequestException("Tracking link must be an http(s) address");
            }
            return url;
        } catch (IllegalArgumentException e) {
            throw new BadRequestException("Tracking link is not a valid address");
        }
    }
}
