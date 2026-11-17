package br.com.ecommerce.backend.service;

import br.com.ecommerce.backend.entity.Product;
import br.com.ecommerce.backend.entity.ProductImage;
import br.com.ecommerce.backend.exception.BadRequestException;
import br.com.ecommerce.backend.exception.ResourceNotFoundException;
import br.com.ecommerce.backend.repository.ProductRepository;
import br.com.ecommerce.backend.storage.FileStorage;
import br.com.ecommerce.backend.storage.ImageType;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.web.multipart.MultipartFile;

import javax.imageio.ImageIO;
import javax.imageio.ImageReader;
import javax.imageio.stream.ImageInputStream;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class ProductImageService {

    public static final int MAX_IMAGES_PER_PRODUCT = 8;
    static final int MAX_SIDE_PX = 8000;
    static final int MAX_ALT_LENGTH = 255;

    private final ProductRepository productRepository;
    private final FileStorage fileStorage;

    @Transactional
    public ProductImage add(Long productId, MultipartFile file, String alt) {
        Product product = lockProduct(productId);

        if (product.getImages().size() >= MAX_IMAGES_PER_PRODUCT) {
            throw new BadRequestException("A product can have at most " + MAX_IMAGES_PER_PRODUCT + " photos");
        }
        if (alt != null && alt.length() > MAX_ALT_LENGTH) {
            throw new BadRequestException("Alt text must have at most " + MAX_ALT_LENGTH + " characters");
        }

        byte[] content = readBytes(file);
        ImageType type = ImageType.detect(content)
                .orElseThrow(() -> new BadRequestException("Unsupported file: send a JPEG, PNG or WebP image"));
        if (!type.isComplete(content)) {
            throw new BadRequestException("The file looks truncated or corrupted");
        }
        validateDimensions(content, type);

        String key = fileStorage.store(content, type.extension());
        // If the transaction rolls back (e.g. DB error), do not leave an orphan file on disk.
        runAfterCompletion(status -> {
            if (status != TransactionSynchronization.STATUS_COMMITTED) {
                fileStorage.delete(key);
            }
        });

        ProductImage image = new ProductImage();
        image.setProduct(product);
        image.setFileKey(key);
        image.setPosition(product.getImages().stream()
                .mapToInt(ProductImage::getPosition).max().orElse(-1) + 1);
        image.setAltText(alt == null || alt.isBlank() ? null : alt.trim());
        image.setCreatedAt(LocalDateTime.now());
        product.getImages().add(image);

        productRepository.flush();
        return image;
    }

    @Transactional
    public void remove(Long productId, Long imageId) {
        Product product = lockProduct(productId);

        ProductImage image = product.getImages().stream()
                .filter(i -> i.getId().equals(imageId))
                .findFirst()
                .orElseThrow(() -> new ResourceNotFoundException("Image not found"));

        product.getImages().remove(image); // orphanRemoval deletes the row
        String key = image.getFileKey();
        // Only delete the file once the row deletion is really committed.
        runAfterCompletion(status -> {
            if (status == TransactionSynchronization.STATUS_COMMITTED) {
                fileStorage.delete(key);
            }
        });
    }

    @Transactional
    public List<ProductImage> reorder(Long productId, List<Long> imageIds) {
        Product product = lockProduct(productId);

        Map<Long, ProductImage> byId = product.getImages().stream()
                .collect(Collectors.toMap(ProductImage::getId, Function.identity()));
        if (imageIds.size() != byId.size() || new HashSet<>(imageIds).size() != imageIds.size()
                || !byId.keySet().containsAll(imageIds)) {
            throw new BadRequestException("imageIds must list every photo of the product exactly once");
        }

        for (int i = 0; i < imageIds.size(); i++) {
            byId.get(imageIds.get(i)).setPosition(i);
        }
        List<ProductImage> ordered = new ArrayList<>(product.getImages());
        ordered.sort(Comparator.comparing(ProductImage::getPosition));
        product.getImages().sort(Comparator.comparing(ProductImage::getPosition));
        return ordered;
    }

    private Product lockProduct(Long productId) {
        return productRepository.findByIdForUpdate(productId)
                .orElseThrow(() -> new ResourceNotFoundException("Product not found"));
    }

    private byte[] readBytes(MultipartFile file) {
        if (file == null || file.isEmpty()) {
            throw new BadRequestException("File is empty");
        }
        try {
            return file.getBytes();
        } catch (IOException e) {
            throw new UncheckedIOException("Could not read the uploaded file", e);
        }
    }

    /**
     * Reads only the image header (no full decode, so a "pixel bomb" cannot eat memory) and checks the
     * file really is a decodable image of sane size. WebP has no reader in the JDK, so for it we rely on
     * the magic bytes plus the upload size limit.
     */
    private void validateDimensions(byte[] content, ImageType type) {
        if (type == ImageType.WEBP) {
            return;
        }
        try (ImageInputStream in = ImageIO.createImageInputStream(new ByteArrayInputStream(content))) {
            Iterator<ImageReader> readers = ImageIO.getImageReaders(in);
            if (!readers.hasNext()) {
                throw new BadRequestException("The file is not a valid image");
            }
            ImageReader reader = readers.next();
            try {
                reader.setInput(in);
                int width = reader.getWidth(0);
                int height = reader.getHeight(0);
                if (width < 1 || height < 1 || width > MAX_SIDE_PX || height > MAX_SIDE_PX) {
                    throw new BadRequestException("Image dimensions must be at most " + MAX_SIDE_PX + "px per side");
                }
            } finally {
                reader.dispose();
            }
        } catch (IOException | RuntimeException e) {
            if (e instanceof BadRequestException bre) {
                throw bre;
            }
            throw new BadRequestException("The file is not a valid image");
        }
    }

    private void runAfterCompletion(java.util.function.IntConsumer action) {
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override
            public void afterCompletion(int status) {
                action.accept(status);
            }
        });
    }
}
