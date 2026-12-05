package com.college.doccategorization.exception;

/**
 * Thrown when a document is requested by UUID and cannot be found
 * (or has been soft-deleted).
 */
public class DocumentNotFoundException extends RuntimeException {

    public DocumentNotFoundException(String documentUuid) {
        super("Document not found: " + documentUuid);
    }
}
