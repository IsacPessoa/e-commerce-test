package br.com.ecommerce.backend.storage;

import br.com.ecommerce.backend.exception.ResourceNotFoundException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.FileSystemResource;
import org.springframework.core.io.Resource;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.UUID;
import java.util.regex.Pattern;

@Component
public class LocalFileStorage implements FileStorage {

    private static final Logger log = LoggerFactory.getLogger(LocalFileStorage.class);

    /** The only shape of key we ever generate. Anything else (../, slashes, odd chars) is rejected up front. */
    private static final Pattern VALID_KEY = Pattern.compile("^[0-9a-f]{32}\\.(jpg|png|webp)$");

    private final Path root;

    public LocalFileStorage(@Value("${app.storage.local-dir:uploads}") String dir) {
        this.root = Path.of(dir).toAbsolutePath().normalize();
        try {
            Files.createDirectories(root);
        } catch (IOException e) {
            throw new UncheckedIOException("Could not create storage directory " + root, e);
        }
    }

    @Override
    public String store(byte[] content, String extension) {
        String key = UUID.randomUUID().toString().replace("-", "") + "." + extension;
        if (!VALID_KEY.matcher(key).matches()) {
            throw new IllegalArgumentException("Unsupported extension: " + extension);
        }
        try {
            Files.write(root.resolve(key), content);
        } catch (IOException e) {
            throw new UncheckedIOException("Could not store file", e);
        }
        return key;
    }

    @Override
    public Resource load(String key) {
        Path file = resolve(key);
        if (file == null || !Files.isRegularFile(file)) {
            throw new ResourceNotFoundException("Image not found");
        }
        return new FileSystemResource(file);
    }

    @Override
    public void delete(String key) {
        Path file = resolve(key);
        if (file == null) {
            return;
        }
        try {
            Files.deleteIfExists(file);
        } catch (IOException e) {
            log.warn("Could not delete stored file {}", key, e);
        }
    }

    private Path resolve(String key) {
        if (key == null || !VALID_KEY.matcher(key).matches()) {
            return null;
        }
        Path file = root.resolve(key).normalize();
        return file.startsWith(root) ? file : null;
    }
}
