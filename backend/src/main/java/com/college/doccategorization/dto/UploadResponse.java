package com.college.doccategorization.dto;

import java.util.ArrayList;
import java.util.List;

/**
 * Result of an upload request: per-file status plus the created document
 * metadata on success.
 */
public class UploadResponse {

    private String status;
    private String message;
    private DocumentResponse document;
    private List<DocumentResponse> documents = new ArrayList<>();
    private List<FailedFile> failed = new ArrayList<>();

    public static UploadResponse single(DocumentResponse document) {
        UploadResponse response = new UploadResponse();
        response.setStatus("SUCCESS");
        response.setDocument(document);
        return response;
    }

    public static UploadResponse multiple(List<DocumentResponse> saved, List<FailedFile> failed) {
        UploadResponse response = new UploadResponse();
        response.setDocuments(saved);
        response.setFailed(failed);
        response.setStatus(failed.isEmpty() ? "SUCCESS" : (saved.isEmpty() ? "FAILED" : "PARTIAL"));
        return response;
    }

    public String getStatus() {
        return status;
    }

    public void setStatus(String status) {
        this.status = status;
    }

    public String getMessage() {
        return message;
    }

    public void setMessage(String message) {
        this.message = message;
    }

    public DocumentResponse getDocument() {
        return document;
    }

    public void setDocument(DocumentResponse document) {
        this.document = document;
    }

    public List<DocumentResponse> getDocuments() {
        return documents;
    }

    public void setDocuments(List<DocumentResponse> documents) {
        this.documents = documents;
    }

    public List<FailedFile> getFailed() {
        return failed;
    }

    public void setFailed(List<FailedFile> failed) {
        this.failed = failed;
    }

    /** Name and reason of a file that was rejected. */
    public static class FailedFile {
        private String filename;
        private String reason;

        public FailedFile() {
        }

        public FailedFile(String filename, String reason) {
            this.filename = filename;
            this.reason = reason;
        }

        public String getFilename() {
            return filename;
        }

        public void setFilename(String filename) {
            this.filename = filename;
        }

        public String getReason() {
            return reason;
        }

        public void setReason(String reason) {
            this.reason = reason;
        }
    }
}
