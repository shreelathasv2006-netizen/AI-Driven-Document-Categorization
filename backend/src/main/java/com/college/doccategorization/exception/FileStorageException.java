package com.college.doccategorization.exception;

/**
 * Raised when the file cannot be read from or written to the storage
 * directory.
 */
public class FileStorageException extends RuntimeException {

    private static final long serialVersionUID = 1L;

    public FileStorageException(String message, Throwable cause) {
        super(message, cause);
    }
}
