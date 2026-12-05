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
 * Spring Data JPA repository for {@link Document} entities.
 *
 * <p>Search queries use LIKE-based matching so they work with both MySQL and
 * the H2 in-memory database used in tests. For production scale, the
 * full-text index on the {@code documents} table (created in the V1 migration)
 * can be exploited by switching to a native MATCH … AGAINST query or by
 * introducing a dedicated search engine.</p>
 */
@Repository
public interface DocumentRepository extends JpaRepository<Document, Long> {

    // -------------------------------------------------------------------------
    // Lookup by UUID (public-facing identifier)
    // -------------------------------------------------------------------------

    Optional<Document> findByDocumentUuidAndDeletedFalse(String documentUuid);

    // -------------------------------------------------------------------------
    // Keyword search across text content and metadata
    // -------------------------------------------------------------------------

    /**
     * Searches non-deleted documents by keyword using LIKE across the most
     * relevant columns:
     * <ul>
     *   <li>title</li>
     *   <li>description</li>
     *   <li>extracted_text (PDFBox / POI output)</li>
     *   <li>ocr_text (Google Vision output)</li>
     *   <li>tags</li>
     *   <li>department</li>
     *   <li>original_filename</li>
     * </ul>
     *
     * @param keyword  search term wrapped in % wildcards by the caller
     * @param pageable pagination and sort parameters
     */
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
    Page<Document> searchByKeyword(@Param("keyword") String keyword, Pageable pageable);

    /**
     * Searches with an optional department filter applied on top of the
     * keyword search. Useful for the advanced search panel.
     */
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

    // -------------------------------------------------------------------------
    // Pipeline status queries (used by admin dashboard / other members)
    // -------------------------------------------------------------------------

    Page<Document> findByExtractionStatusAndDeletedFalse(ExtractionStatus status, Pageable pageable);

    Page<Document> findByOcrStatusAndDeletedFalse(OcrStatus status, Pageable pageable);

    // -------------------------------------------------------------------------
    // General listing (non-deleted, most recent first)
    // -------------------------------------------------------------------------

    Page<Document> findByDeletedFalseOrderByCreatedAtDesc(Pageable pageable);
}
