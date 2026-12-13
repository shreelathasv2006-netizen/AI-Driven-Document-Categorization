package com.college.doccategorization.controller;

import com.college.doccategorization.dto.DocumentSearchRequest;
import com.college.doccategorization.dto.DocumentSearchResponse;
import com.college.doccategorization.service.DocumentSearchService;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

/**
 * REST controller for keyword-based document search.
 *
 * <pre>
 * GET /api/v1/documents/search
 *   ?keyword=   (required, 2–200 chars)
 *   &department= (optional)
 *   &page=       (default 0)
 *   &size=       (default 10, max 50)
 * </pre>
 */
@RestController
@RequestMapping("/api/v1/documents")
@CrossOrigin(origins = "*")   // TODO (Member 3): restrict to configured origins once auth is in place
public class DocumentSearchController {

    private final DocumentSearchService documentSearchService;

    public DocumentSearchController(DocumentSearchService documentSearchService) {
        this.documentSearchService = documentSearchService;
    }

    /**
     * Searches documents by keyword with optional department filter.
     *
     * <p>Validation is applied by Spring before this method is invoked.
     * Invalid requests return 400 with field-level error details via
     * {@code GlobalExceptionHandler}.</p>
     *
     * @param request query parameters bound and validated by Spring
     * @return paginated search results
     */
    @GetMapping("/search")
    public ResponseEntity<DocumentSearchResponse> search(@Valid DocumentSearchRequest request) {
        DocumentSearchResponse response = documentSearchService.search(request);
        return ResponseEntity.ok(response);
    }
}
