package com.college.doccategorization.service;

import com.college.doccategorization.dto.DocumentSearchRequest;
import com.college.doccategorization.dto.DocumentSearchResponse;
import com.college.doccategorization.dto.DocumentSummaryDto;
import com.college.doccategorization.entity.Document;
import com.college.doccategorization.repository.DocumentRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;

import java.util.List;

/**
 * Keyword search over documents.
 *
 * <p>Search is performed using LIKE queries against title, description,
 * extracted text, OCR text, tags, department, and original filename.
 * Both PDFBox/POI-extracted text and Google Vision OCR text are searched,
 * so every document regardless of its extraction path is discoverable.</p>
 */
@Service
public class DocumentSearchService {

    private static final Logger log = LoggerFactory.getLogger(DocumentSearchService.class);

    private final DocumentRepository documentRepository;

    public DocumentSearchService(DocumentRepository documentRepository) {
        this.documentRepository = documentRepository;
    }

    // -------------------------------------------------------------------------
    // Public API
    // -------------------------------------------------------------------------

    /**
     * Executes a keyword search and returns a paginated result.
     *
     * @param request validated search parameters
     * @return paginated list of matching documents
     */
    public DocumentSearchResponse search(DocumentSearchRequest request) {
        String keyword    = buildLikePattern(request.getKeyword());
        String department = request.getDepartment();
        Pageable pageable = PageRequest.of(request.getPage(), request.getSize());

        log.debug("Searching for keyword='{}' department='{}' page={} size={}",
                request.getKeyword(), department, request.getPage(), request.getSize());

        Page<Document> page;
        if (department != null && !department.isBlank()) {
            page = documentRepository.searchByKeywordAndDepartment(keyword, department, pageable);
        } else {
            page = documentRepository.searchByKeyword(keyword, pageable);
        }

        List<DocumentSummaryDto> results = page.getContent().stream()
                .map(DocumentSummaryDto::from)
                .toList();

        return DocumentSearchResponse.of(
                results,
                page.getTotalElements(),
                page.getTotalPages(),
                page.getNumber(),
                page.getSize(),
                request.getKeyword());
    }

    // -------------------------------------------------------------------------
    // Private helpers
    // -------------------------------------------------------------------------

    /**
     * Wraps the keyword in SQL LIKE wildcards and strips leading/trailing
     * whitespace. Each word in a multi-word query is treated as a single
     * phrase to keep behaviour predictable.
     */
    private String buildLikePattern(String keyword) {
        return "%" + keyword.strip() + "%";
    }
}
