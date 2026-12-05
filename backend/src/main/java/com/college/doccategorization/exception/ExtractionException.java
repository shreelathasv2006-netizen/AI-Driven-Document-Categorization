package com.college.doccategorization.exception;

/**
 * Thrown when text extraction or OCR processing fails in a way that
 * should surface as a 500-level error to the caller.
 */
public class ExtractionException extends RuntimeException {

    public ExtractionException(String message) {
        super(message);
    }

    public ExtractionException(String message, Throwable cause) {
        super(message, cause);
    }
}
