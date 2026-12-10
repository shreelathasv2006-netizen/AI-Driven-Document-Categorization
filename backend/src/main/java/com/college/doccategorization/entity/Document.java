package com.college.doccategorization.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.LocalDateTime;

/**
 * Metadata of a stored document. The physical file lives on the server
 * filesystem under a unique stored filename; only the relative path is
 * persisted here.
 */
@Entity
@Table(name = "documents")
public class Document {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id")
    private Long id;

    /** Original filename supplied by the user, sanitised. Never used on disk. */
    @Column(name = "original_filename", nullable = false, length = 255)
    private String originalFilename;

    /** Unique server-side filename under which the file is stored. */
    @Column(name = "stored_filename", nullable = false, unique = true, length = 255)
    private String storedFilename;

    /** MIME type verified from the file signature. */
    @Column(name = "file_type", nullable = false, length = 100)
    private String fileType;

    /** Lowercase extension without the dot, e.g. "pdf". */
    @Column(name = "file_extension", nullable = false, length = 20)
    private String fileExtension;

    /** Size in bytes. */
    @Column(name = "file_size", nullable = false)
    private Long fileSize;

    /** Path of the file inside the storage root, relative to that root. */
    @Column(name = "file_path", nullable = false, length = 500)
    private String filePath;

    @Column(name = "upload_date", nullable = false)
    private LocalDateTime uploadDate;

    public Document() {
        // JPA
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

    public String getStoredFilename() {
        return storedFilename;
    }

    public void setStoredFilename(String storedFilename) {
        this.storedFilename = storedFilename;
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

    public String getFilePath() {
        return filePath;
    }

    public void setFilePath(String filePath) {
        this.filePath = filePath;
    }

    public LocalDateTime getUploadDate() {
        return uploadDate;
    }

    public void setUploadDate(LocalDateTime uploadDate) {
        this.uploadDate = uploadDate;
    }
}
