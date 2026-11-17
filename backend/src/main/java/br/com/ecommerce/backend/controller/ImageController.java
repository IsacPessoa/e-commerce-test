package br.com.ecommerce.backend.controller;

import br.com.ecommerce.backend.storage.FileStorage;
import br.com.ecommerce.backend.storage.ImageType;
import lombok.RequiredArgsConstructor;
import org.springframework.core.io.Resource;
import org.springframework.http.CacheControl;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.time.Duration;

/** Public: the storefront shows photos to anonymous visitors. */
@RestController
@RequestMapping("/api/images")
@RequiredArgsConstructor
public class ImageController {

    private final FileStorage fileStorage;

    @GetMapping("/{key}")
    public ResponseEntity<Resource> get(@PathVariable String key) {
        Resource resource = fileStorage.load(key);
        String ext = key.substring(key.lastIndexOf('.') + 1);
        MediaType mediaType = ImageType.fromExtension(ext)
                .map(t -> MediaType.parseMediaType(t.mediaType()))
                .orElse(MediaType.APPLICATION_OCTET_STREAM);

        // The key is random and never reused, so the content behind a URL never changes: cache it hard.
        return ResponseEntity.ok()
                .contentType(mediaType)
                .cacheControl(CacheControl.maxAge(Duration.ofDays(365)).cachePublic().immutable())
                .body(resource);
    }
}
