package com.college.doccategorization.entity;

import jakarta.persistence.*;
import java.time.LocalDateTime;

/**
 * JPA entity representing a document stored in the system.
 *
 * <p>Maps to the {@code documents} table defined in
 * {@code database/schema/V1__create_documents_table.sql}.</p>
 *
 * <p><strong>Cross-member integration notes:</strong></p>
 * <ul>
 *   <li>{@code uploadedByUserId} – nullable stub for Member 3 (auth).
 *       Once the {@code users} table exists, Member 3 should add a
 *       {@code @ManyToOne} relationship and a FK constraint in a new
 *       migration.</li>
 *   <li>{@code categoryId} – nullable stub for Member 2 (categorisation).
 *       Same pattern applies.</li>
 *   <li>{@code predictedCategory}, {@code predictionScore} – populated by
 *       Member 2's ML pipeline after upload.</li>
 * </ul>
 */
@Entity
@Table(name = "documents")
public class Document {

    // -------------------------------------------------------------------------
    // Identity
    // -------------------------------------------------------------------------

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id", nullable = false, updatable = false)
    private Long id;

    @Column(name = "document_uuid", nullable = false, unique = true, length = 36, updatable = false)
    private String documentUuid;

    // -------------------------------------------------------------------------
    // File metadata
    // -------------------------------------------------------------------------

    @Column(name = "original_filename", nullable = false, length = 512)
    private String originalFilename;

    @Column(name = "stored_filename", nullable = false, unique = true, length = 512)
    private String storedFilename;

    @Column(name = "file_path", nullable = false, length = 1024)
    private String filePath;

    @Column(name = "file_size_bytes", nullable = false)
    private Long fileSizeBytes = 0L;

    @Column(name = "mime_type", nullable = false, length = 128)
    private String mimeType;

    @Column(name = "file_extension", nullable = false, length = 16)
    private String fileExtension;

    // -------------------------------------------------------------------------
    // Descriptive metadata
    // -------------------------------------------------------------------------

    @Column(name = "title", nullable = false, length = 512)
    private String title;

    @Column(name = "description", columnDefinition = "TEXT")
    private String description;

    @Column(name = "department", length = 256)
    private String department;

    @Column(name = "academic_year", length = 16)
    private String academicYear;

    @Column(name = "tags", columnDefinition = "TEXT")
    private String tags;

    // -------------------------------------------------------------------------
    // Cross-member FK stubs (no FK constraints until referenced tables exist)
    // -------------------------------------------------------------------------

    /** Nullable FK stub — Member 3 (auth) will wire this to the users table. */
    @Column(name = "uploaded_by_user_id")
    private Long uploadedByUserId;

    /** Nullable FK stub — Member 2 (categorisation) will wire this to the categories table. */
    @Column(name = "category_id")
    private Long categoryId;

    // -------------------------------------------------------------------------
    // Text extraction (PDFBox / POI)
    // -------------------------------------------------------------------------

    @Column(name = "extracted_text", columnDefinition = "LONGTEXT")
    private String extractedText;

    @Enumerated(EnumType.STRING)
    @Column(name = "extraction_status", nullable = false, length = 20)
    private ExtractionStatus extractionStatus = ExtractionStatus.PENDING;

    @Column(name = "extraction_error", columnDefinition = "TEXT")
    private String extractionError;

    // -------------------------------------------------------------------------
    // OCR (Google Cloud Vision)
    // -------------------------------------------------------------------------

    @Column(name = "ocr_text", columnDefinition = "LONGTEXT")
    private String ocrText;

    @Enumerated(EnumType.STRING)
    @Column(name = "ocr_status", nullable = false, length = 20)
    private OcrStatus ocrStatus = OcrStatus.NOT_REQUIRED;

    @Column(name = "ocr_error", columnDefinition = "TEXT")
    private String ocrError;

    // -------------------------------------------------------------------------
    // AI categorisation hook (Member 2)
    // -------------------------------------------------------------------------

    @Column(name = "predicted_category", length = 256)
    private String predictedCategory;

    @Column(name = "prediction_score", precision = 5, scale = 4)
    private java.math.BigDecimal predictionScore;

    // -------------------------------------------------------------------------
    // Lifecycle
    // -------------------------------------------------------------------------

    @Column(name = "is_deleted", nullable = false)
    private boolean deleted = false;

    @Column(name = "deleted_at")
    private LocalDateTime deletedAt;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;

    @PrePersist
    protected void onCreate() {
        LocalDateTime now = LocalDateTime.now();
        this.createdAt = now;
        this.updatedAt = now;
    }

    @PreUpdate
    protected void onUpdate() {
        this.updatedAt = LocalDateTime.now();
    }

    // -------------------------------------------------------------------------
    // Getters and setters
    // -------------------------------------------------------------------------

    public Long getId() { return id; }

    public String getDocumentUuid() { return documentUuid; }
    public void setDocumentUuid(String documentUuid) { this.documentUuid = documentUuid; }

    public String getOriginalFilename() { return originalFilename; }
    public void setOriginalFilename(String originalFilename) { this.originalFilename = originalFilename; }

    public String getStoredFilename() { return storedFilename; }
    public void setStoredFilename(String storedFilename) { this.storedFilename = storedFilename; }

    public String getFilePath() { return filePath; }
    public void setFilePath(String filePath) { this.filePath = filePath; }

    public Long getFileSizeBytes() { return fileSizeBytes; }
    public void setFileSizeBytes(Long fileSizeBytes) { this.fileSizeBytes = fileSizeBytes; }

    public String getMimeType() { return mimeType; }
    public void setMimeType(String mimeType) { this.mimeType = mimeType; }

    public String getFileExtension() { return fileExtension; }
    public void setFileExtension(String fileExtension) { this.fileExtension = fileExtension; }

    public String getTitle() { return title; }
    public void setTitle(String title) { this.title = title; }

    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }

    public String getDepartment() { return department; }
    public void setDepartment(String department) { this.department = department; }

    public String getAcademicYear() { return academicYear; }
    public void setAcademicYear(String academicYear) { this.academicYear = academicYear; }

    public String getTags() { return tags; }
    public void setTags(String tags) { this.tags = tags; }

    public Long getUploadedByUserId() { return uploadedByUserId; }
    public void setUploadedByUserId(Long uploadedByUserId) { this.uploadedByUserId = uploadedByUserId; }

    public Long getCategoryId() { return categoryId; }
    public void setCategoryId(Long categoryId) { this.categoryId = categoryId; }

    public String getExtractedText() { return extractedText; }
    public void setExtractedText(String extractedText) { this.extractedText = extractedText; }

    public ExtractionStatus getExtractionStatus() { return extractionStatus; }
    public void setExtractionStatus(ExtractionStatus extractionStatus) { this.extractionStatus = extractionStatus; }

    public String getExtractionError() { return extractionError; }
    public void setExtractionError(String extractionError) { this.extractionError = extractionError; }

    public String getOcrText() { return ocrText; }
    public void setOcrText(String ocrText) { this.ocrText = ocrText; }

    public OcrStatus getOcrStatus() { return ocrStatus; }
    public void setOcrStatus(OcrStatus ocrStatus) { this.ocrStatus = ocrStatus; }

    public String getOcrError() { return ocrError; }
    public void setOcrError(String ocrError) { this.ocrError = ocrError; }

    public String getPredictedCategory() { return predictedCategory; }
    public void setPredictedCategory(String predictedCategory) { this.predictedCategory = predictedCategory; }

    public java.math.BigDecimal getPredictionScore() { return predictionScore; }
    public void setPredictionScore(java.math.BigDecimal predictionScore) { this.predictionScore = predictionScore; }

    public boolean isDeleted() { return deleted; }
    public void setDeleted(boolean deleted) { this.deleted = deleted; }

    public LocalDateTime getDeletedAt() { return deletedAt; }
    public void setDeletedAt(LocalDateTime deletedAt) { this.deletedAt = deletedAt; }

    public LocalDateTime getCreatedAt() { return createdAt; }

    public LocalDateTime getUpdatedAt() { return updatedAt; }

    // -------------------------------------------------------------------------
    // Convenience helper: returns the best available text for search indexing
    // -------------------------------------------------------------------------

    /**
     * Returns the most useful text content for display or search preview.
     * Prefers locally extracted text; falls back to OCR text.
     */
    public String getBestAvailableText() {
        if (extractedText != null && !extractedText.isBlank()) return extractedText;
        if (ocrText != null && !ocrText.isBlank()) return ocrText;
        return "";
    }
}
