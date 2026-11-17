package br.com.ecommerce.backend.dto;

import br.com.ecommerce.backend.entity.ProductImage;

public record ImageResponse(Long id, String url, String alt) {

    public static final String URL_PREFIX = "/api/images/";

    public static ImageResponse from(ProductImage image) {
        return new ImageResponse(image.getId(), urlOf(image), image.getAltText());
    }

    /** Public URL of an image, or null when there is none. */
    public static String urlOf(ProductImage image) {
        return image == null ? null : URL_PREFIX + image.getFileKey();
    }
}
