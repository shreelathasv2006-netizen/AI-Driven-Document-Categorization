package com.college.doccategorization.exception;

/**
 * Thrown when a document cannot be found by its database ID or UUID.
 */
public class DocumentNotFoundException extends RuntimeException {

    private static final long serialVersionUID = 1L;

    /**
     * Creates an exception for a missing document identified by database ID.
     */
    public DocumentNotFoundException(Long id) {
        super("Document with id " + id + " was not found.");
    }

    /**
     * Creates an exception for a missing document identified by UUID.
     */
    public DocumentNotFoundException(String documentUuid) {
        super("Document not found: " + documentUuid);
    }
}