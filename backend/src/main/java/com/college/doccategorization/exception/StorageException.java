package com.college.doccategorization.exception;

/**
 * Thrown when a file cannot be read from or written to the storage directory,
 * or when a path traversal attempt is detected.
 */
public class StorageException extends RuntimeException {

    public StorageException(String message) {
        super(message);
    }

    public StorageException(String message, Throwable cause) {
        super(message, cause);
    }
}
