package net.bugleplanet.backend.storage;

// The object storage did not take or give back a picture (network, wrong keys, a full or missing bucket)
public class StorageException extends RuntimeException {
    public StorageException(String message) {
        super(message);
    }

    public StorageException(String message, Throwable cause) {
        super(message, cause);
    }
}
