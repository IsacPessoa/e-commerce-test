package br.com.ecommerce.backend.storage;

import java.nio.charset.StandardCharsets;
import java.util.Optional;

/**
 * Image formats we accept. Detection looks at the file's first bytes (magic numbers), never at the
 * client-provided name or Content-Type, which anyone can fake. SVG is deliberately not accepted:
 * it can carry scripts.
 */
public enum ImageType {

    JPEG("jpg", "image/jpeg"),
    PNG("png", "image/png"),
    WEBP("webp", "image/webp");

    private final String extension;
    private final String mediaType;

    ImageType(String extension, String mediaType) {
        this.extension = extension;
        this.mediaType = mediaType;
    }

    public String extension() {
        return extension;
    }

    public String mediaType() {
        return mediaType;
    }

    public static Optional<ImageType> detect(byte[] b) {
        if (b == null) {
            return Optional.empty();
        }
        if (b.length >= 3 && (b[0] & 0xFF) == 0xFF && (b[1] & 0xFF) == 0xD8 && (b[2] & 0xFF) == 0xFF) {
            return Optional.of(JPEG);
        }
        if (b.length >= 8 && (b[0] & 0xFF) == 0x89 && b[1] == 'P' && b[2] == 'N' && b[3] == 'G'
                && b[4] == 0x0D && b[5] == 0x0A && b[6] == 0x1A && b[7] == 0x0A) {
            return Optional.of(PNG);
        }
        if (b.length >= 12 && "RIFF".equals(new String(b, 0, 4, StandardCharsets.US_ASCII))
                && "WEBP".equals(new String(b, 8, 4, StandardCharsets.US_ASCII))) {
            return Optional.of(WEBP);
        }
        return Optional.empty();
    }

    /**
     * Cheap truncation check (no decoding): PNG must end with the IEND chunk, JPEG with the EOI marker
     * (ignoring trailing zero padding) and WebP's RIFF header must not promise more bytes than we have.
     * It does not prove the pixels are intact, only that the upload was not cut short.
     */
    public boolean isComplete(byte[] b) {
        switch (this) {
            case PNG -> {
                byte[] iend = {0, 0, 0, 0, 'I', 'E', 'N', 'D', (byte) 0xAE, 0x42, 0x60, (byte) 0x82};
                if (b.length < iend.length) {
                    return false;
                }
                for (int i = 0; i < iend.length; i++) {
                    if (b[b.length - iend.length + i] != iend[i]) {
                        return false;
                    }
                }
                return true;
            }
            case JPEG -> {
                int end = b.length;
                while (end > 0 && b[end - 1] == 0) {
                    end--;
                }
                return end >= 2 && (b[end - 2] & 0xFF) == 0xFF && (b[end - 1] & 0xFF) == 0xD9;
            }
            case WEBP -> {
                long riffSize = (b[4] & 0xFFL) | (b[5] & 0xFFL) << 8 | (b[6] & 0xFFL) << 16 | (b[7] & 0xFFL) << 24;
                return riffSize + 8 <= b.length;
            }
            default -> {
                return false;
            }
        }
    }

    public static Optional<ImageType> fromExtension(String ext) {
        for (ImageType t : values()) {
            if (t.extension.equals(ext)) {
                return Optional.of(t);
            }
        }
        return Optional.empty();
    }
}
