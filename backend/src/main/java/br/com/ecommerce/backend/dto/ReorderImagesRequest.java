package br.com.ecommerce.backend.dto;

import jakarta.validation.constraints.NotEmpty;

import java.util.List;

/** Image ids in the desired order; the first one becomes the main photo. */
public record ReorderImagesRequest(@NotEmpty List<Long> imageIds) {
}
