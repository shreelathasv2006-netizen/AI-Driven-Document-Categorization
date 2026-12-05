package com.college.doccategorization.dto;

import com.college.doccategorization.entity.Document;
import com.college.doccategorization.entity.ExtractionStatus;
import com.college.doccategorization.entity.OcrStatus;

import java.time.LocalDateTime;

/**
 * Lightweight document representation returned in search results and listings.
 *
 * <p>Does not include full extracted text to keep response sizes manageable.
 * A short {@code textPreview} (first 300 characters) is included for search
 * result snippets.</p>
 */
public class DocumentSummaryDto {

    private String documentUuid;
    private String title;
    private String originalFilename;
    private String mimeType;
    private String fileExtension;
    private Long fileSizeBytes;
    private String department;
    private String academicYear;
    private String tags;
    private String predictedCategory;
    private ExtractionStatus extractionStatus;
    private OcrStatus ocrStatus;
    private String textPreview;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;

    // View and download URL hints (populated by the controller)
    private String viewUrl;
    private String downloadUrl;

    // -------------------------------------------------------------------------
    // Static factory
    // -------------------------------------------------------------------------

    private static final int PREVIEW_LENGTH = 300;

    public static DocumentSummaryDto from(Document doc) {
        DocumentSummaryDto dto = new DocumentSummaryDto();
        dto.documentUuid      = doc.getDocumentUuid();
        dto.title             = doc.getTitle();
        dto.originalFilename  = doc.getOriginalFilename();
        dto.mimeType          = doc.getMimeType();
        dto.fileExtension     = doc.getFileExtension();
        dto.fileSizeBytes     = doc.getFileSizeBytes();
        dto.department        = doc.getDepartment();
        dto.academicYear      = doc.getAcademicYear();
        dto.tags              = doc.getTags();
        dto.predictedCategory = doc.getPredictedCategory();
        dto.extractionStatus  = doc.getExtractionStatus();
        dto.ocrStatus         = doc.getOcrStatus();
        dto.createdAt         = doc.getCreatedAt();
        dto.updatedAt         = doc.getUpdatedAt();

        // Build text preview from best available text
        String best = doc.getBestAvailableText();
        dto.textPreview = best.length() > PREVIEW_LENGTH
                ? best.substring(0, PREVIEW_LENGTH) + "…"
                : best;

        dto.viewUrl     = "/api/v1/documents/" + doc.getDocumentUuid() + "/view";
        dto.downloadUrl = "/api/v1/documents/" + doc.getDocumentUuid() + "/download";

        return dto;
    }

    // -------------------------------------------------------------------------
    // Getters and setters
    // -------------------------------------------------------------------------

    public String getDocumentUuid() { return documentUuid; }
    public void setDocumentUuid(String documentUuid) { this.documentUuid = documentUuid; }

    public String getTitle() { return title; }
    public void setTitle(String title) { this.title = title; }

    public String getOriginalFilename() { return originalFilename; }
    public void setOriginalFilename(String originalFilename) { this.originalFilename = originalFilename; }

    public String getMimeType() { return mimeType; }
    public void setMimeType(String mimeType) { this.mimeType = mimeType; }

    public String getFileExtension() { return fileExtension; }
    public void setFileExtension(String fileExtension) { this.fileExtension = fileExtension; }

    public Long getFileSizeBytes() { return fileSizeBytes; }
    public void setFileSizeBytes(Long fileSizeBytes) { this.fileSizeBytes = fileSizeBytes; }

    public String getDepartment() { return department; }
    public void setDepartment(String department) { this.department = department; }

    public String getAcademicYear() { return academicYear; }
    public void setAcademicYear(String academicYear) { this.academicYear = academicYear; }

    public String getTags() { return tags; }
    public void setTags(String tags) { this.tags = tags; }

    public String getPredictedCategory() { return predictedCategory; }
    public void setPredictedCategory(String predictedCategory) { this.predictedCategory = predictedCategory; }

    public ExtractionStatus getExtractionStatus() { return extractionStatus; }
    public void setExtractionStatus(ExtractionStatus extractionStatus) { this.extractionStatus = extractionStatus; }

    public OcrStatus getOcrStatus() { return ocrStatus; }
    public void setOcrStatus(OcrStatus ocrStatus) { this.ocrStatus = ocrStatus; }

    public String getTextPreview() { return textPreview; }
    public void setTextPreview(String textPreview) { this.textPreview = textPreview; }

    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }

    public LocalDateTime getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(LocalDateTime updatedAt) { this.updatedAt = updatedAt; }

    public String getViewUrl() { return viewUrl; }
    public void setViewUrl(String viewUrl) { this.viewUrl = viewUrl; }

    public String getDownloadUrl() { return downloadUrl; }
    public void setDownloadUrl(String downloadUrl) { this.downloadUrl = downloadUrl; }
}
