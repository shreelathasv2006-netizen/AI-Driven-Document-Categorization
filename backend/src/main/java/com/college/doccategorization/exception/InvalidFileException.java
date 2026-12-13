package com.college.doccategorization.exception;

/**
 * Raised when an uploaded file fails validation (unsupported type, empty,
 * too large, corrupted signature, unsafe filename).
 */
public class InvalidFileException extends RuntimeException {

    private static final long serialVersionUID = 1L;

    public InvalidFileException(String message) {
        super(message);
    }
}
