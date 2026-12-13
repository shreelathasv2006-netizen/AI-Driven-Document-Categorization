package com.college.doccategorization.repository;

import com.college.doccategorization.entity.Document;
import com.college.doccategorization.entity.ExtractionStatus;
import com.college.doccategorization.entity.OcrStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.Optional;

/**
 * Spring Data JPA repository for Document records.
 *
 * Supports document lookup, keyword search, status filtering,
 * and pagination.
 */
@Repository
public interface DocumentRepository extends JpaRepository<Document, Long> {

    // Member 2: document upload lookups

    Optional<Document> findByStoredFilename(String storedFilename);

    Optional<Document> findByOriginalFilenameIgnoreCase(String originalFilename);

    // Member 4: lookup by public UUID

    Optional<Document> findByDocumentUuidAndDeletedFalse(String documentUuid);

    // Member 4: keyword search

    @Query("""
            SELECT d FROM Document d
            WHERE d.deleted = false
              AND (
                   LOWER(d.title)            LIKE LOWER(:keyword)
                OR LOWER(d.description)      LIKE LOWER(:keyword)
                OR LOWER(d.extractedText)    LIKE LOWER(:keyword)
                OR LOWER(d.ocrText)          LIKE LOWER(:keyword)
                OR LOWER(d.tags)             LIKE LOWER(:keyword)
                OR LOWER(d.department)       LIKE LOWER(:keyword)
                OR LOWER(d.originalFilename) LIKE LOWER(:keyword)
              )
            ORDER BY d.createdAt DESC
            """)
    Page<Document> searchByKeyword(
            @Param("keyword") String keyword,
            Pageable pageable);

    // Member 4: keyword search with department filter

    @Query("""
            SELECT d FROM Document d
            WHERE d.deleted = false
              AND (
                   LOWER(d.title)            LIKE LOWER(:keyword)
                OR LOWER(d.description)      LIKE LOWER(:keyword)
                OR LOWER(d.extractedText)    LIKE LOWER(:keyword)
                OR LOWER(d.ocrText)          LIKE LOWER(:keyword)
                OR LOWER(d.tags)             LIKE LOWER(:keyword)
                OR LOWER(d.department)       LIKE LOWER(:keyword)
                OR LOWER(d.originalFilename) LIKE LOWER(:keyword)
              )
              AND (:department IS NULL OR LOWER(d.department) = LOWER(:department))
            ORDER BY d.createdAt DESC
            """)
    Page<Document> searchByKeywordAndDepartment(
            @Param("keyword") String keyword,
            @Param("department") String department,
            Pageable pageable);

    // Member 4: extraction and OCR status queries

    Page<Document> findByExtractionStatusAndDeletedFalse(
            ExtractionStatus status,
            Pageable pageable);

    Page<Document> findByOcrStatusAndDeletedFalse(
            OcrStatus status,
            Pageable pageable);

    // Member 4: list non-deleted documents

    Page<Document> findByDeletedFalseOrderByCreatedAtDesc(Pageable pageable);
}