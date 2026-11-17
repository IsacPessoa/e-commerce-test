package br.com.ecommerce.backend.storage;

import br.com.ecommerce.backend.exception.ResourceNotFoundException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.core.io.Resource;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class LocalFileStorageTest {

    @TempDir
    Path dir;

    LocalFileStorage storage;

    @BeforeEach
    void setUp() {
        storage = new LocalFileStorage(dir.toString());
    }

    @Test
    void storesLoadsAndDeletes() throws IOException {
        byte[] content = {1, 2, 3};

        String key = storage.store(content, "png");

        assertThat(key).matches("[0-9a-f]{32}\\.png");
        Resource resource = storage.load(key);
        assertThat(resource.getContentAsByteArray()).isEqualTo(content);

        storage.delete(key);
        assertThat(Files.exists(dir.resolve(key))).isFalse();
        assertThatThrownBy(() -> storage.load(key)).isInstanceOf(ResourceNotFoundException.class);
    }

    @Test
    void generatesDifferentKeysForTheSameContent() {
        assertThat(storage.store(new byte[]{1}, "jpg")).isNotEqualTo(storage.store(new byte[]{1}, "jpg"));
    }

    @Test
    void refusesUnknownExtensions() {
        assertThatThrownBy(() -> storage.store(new byte[]{1}, "svg")).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> storage.store(new byte[]{1}, "../x")).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void neverLeavesTheStorageDirectory() throws IOException {
        Path outside = Files.writeString(dir.getParent().resolve("secret-" + System.nanoTime() + ".png"), "secret");
        try {
            for (String evil : new String[]{"../" + outside.getFileName(), "..%2F" + outside.getFileName(),
                    "/etc/passwd", "a/b.png", "", "abc.png", "0123456789abcdef0123456789abcdef.exe"}) {
                assertThatThrownBy(() -> storage.load(evil)).isInstanceOf(ResourceNotFoundException.class);
                storage.delete(evil); // must be a harmless no-op
            }
            assertThat(Files.exists(outside)).isTrue();
        } finally {
            Files.deleteIfExists(outside);
        }
    }
}
