package com.college.doccategorization.dto;

import java.util.List;

/**
 * Paginated search result returned by {@code GET /api/v1/documents/search}.
 */
public class DocumentSearchResponse {

    private List<DocumentSummaryDto> results;
    private long totalElements;
    private int totalPages;
    private int currentPage;
    private int pageSize;
    private String keyword;

    // -------------------------------------------------------------------------
    // Static factory
    // -------------------------------------------------------------------------

    public static DocumentSearchResponse of(
            List<DocumentSummaryDto> results,
            long totalElements,
            int totalPages,
            int currentPage,
            int pageSize,
            String keyword) {

        DocumentSearchResponse r = new DocumentSearchResponse();
        r.results       = results;
        r.totalElements = totalElements;
        r.totalPages    = totalPages;
        r.currentPage   = currentPage;
        r.pageSize      = pageSize;
        r.keyword       = keyword;
        return r;
    }

    // -------------------------------------------------------------------------
    // Getters and setters
    // -------------------------------------------------------------------------

    public List<DocumentSummaryDto> getResults() { return results; }
    public void setResults(List<DocumentSummaryDto> results) { this.results = results; }

    public long getTotalElements() { return totalElements; }
    public void setTotalElements(long totalElements) { this.totalElements = totalElements; }

    public int getTotalPages() { return totalPages; }
    public void setTotalPages(int totalPages) { this.totalPages = totalPages; }

    public int getCurrentPage() { return currentPage; }
    public void setCurrentPage(int currentPage) { this.currentPage = currentPage; }

    public int getPageSize() { return pageSize; }
    public void setPageSize(int pageSize) { this.pageSize = pageSize; }

    public String getKeyword() { return keyword; }
    public void setKeyword(String keyword) { this.keyword = keyword; }
}
