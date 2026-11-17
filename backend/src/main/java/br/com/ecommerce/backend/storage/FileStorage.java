package br.com.ecommerce.backend.storage;

import org.springframework.core.io.Resource;

/**
 * Where uploaded files live. The rest of the app only knows keys, so moving from the local disk
 * to S3/MinIO later means writing another implementation of this interface, nothing else.
 */
public interface FileStorage {

    /** Saves the bytes under a freshly generated, unguessable key and returns it. */
    String store(byte[] content, String extension);

    /** Returns the file for a key; throws ResourceNotFoundException for unknown or malformed keys. */
    Resource load(String key);

    /** Removes the file if it exists. Never throws for a missing file. */
    void delete(String key);
}
