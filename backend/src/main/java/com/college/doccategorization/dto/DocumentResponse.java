package com.college.doccategorization.dto;

import com.college.doccategorization.entity.Document;

import java.time.LocalDateTime;

/**
 * Document representation returned to clients. Internal fields such as the
 * absolute storage path are never exposed.
 */
public class DocumentResponse {

    private Long id;
    private String originalFilename;
    private String fileType;
    private String fileExtension;
    private Long fileSize;
    private LocalDateTime uploadDate;
    private String downloadUrl;

    public DocumentResponse() {
    }

    public static DocumentResponse from(Document document) {
        DocumentResponse response = new DocumentResponse();
        response.setId(document.getId());
        response.setOriginalFilename(document.getOriginalFilename());
        response.setFileType(document.getFileType());
        response.setFileExtension(document.getFileExtension());
        response.setFileSize(document.getFileSize());
        response.setUploadDate(document.getUploadDate());
        response.setDownloadUrl("/api/documents/" + document.getId() + "/download");
        return response;
    }

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public String getOriginalFilename() {
        return originalFilename;
    }

    public void setOriginalFilename(String originalFilename) {
        this.originalFilename = originalFilename;
    }

    public String getFileType() {
        return fileType;
    }

    public void setFileType(String fileType) {
        this.fileType = fileType;
    }

    public String getFileExtension() {
        return fileExtension;
    }

    public void setFileExtension(String fileExtension) {
        this.fileExtension = fileExtension;
    }

    public Long getFileSize() {
        return fileSize;
    }

    public void setFileSize(Long fileSize) {
        this.fileSize = fileSize;
    }

    public LocalDateTime getUploadDate() {
        return uploadDate;
    }

    public void setUploadDate(LocalDateTime uploadDate) {
        this.uploadDate = uploadDate;
    }

    public String getDownloadUrl() {
        return downloadUrl;
    }

    public void setDownloadUrl(String downloadUrl) {
        this.downloadUrl = downloadUrl;
    }
}
