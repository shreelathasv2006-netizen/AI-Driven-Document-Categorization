package com.college.doccategorization.exception;

/**
 * Raised when no document exists for the requested identifier.
 */
public class DocumentNotFoundException extends RuntimeException {

    private static final long serialVersionUID = 1L;

    public DocumentNotFoundException(Long id) {
        super("Document with id " + id + " was not found.");
    }
}
