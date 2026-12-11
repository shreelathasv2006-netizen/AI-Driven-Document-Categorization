package com.college.doccategorization;

import com.college.doccategorization.dto.DocumentSearchRequest;
import com.college.doccategorization.dto.DocumentSearchResponse;
import com.college.doccategorization.entity.Document;
import com.college.doccategorization.entity.ExtractionStatus;
import com.college.doccategorization.entity.OcrStatus;
import com.college.doccategorization.repository.DocumentRepository;
import com.college.doccategorization.service.DocumentSearchService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * Unit tests for DocumentSearchService.
 *
 * Uses a mocked DocumentRepository to test search query construction,
 * pagination, and department filtering without a database.
 */
class DocumentSearchServiceTest {

    private DocumentRepository mockRepo;
    private DocumentSearchService service;

    @BeforeEach
    void setUp() {
        mockRepo = mock(DocumentRepository.class);
        service  = new DocumentSearchService(mockRepo);
    }

    // -------------------------------------------------------------------------
    // Basic search
    // -------------------------------------------------------------------------

    @Test
    @DisplayName("returns matching documents for a valid keyword")
    void returnsMatchingDocuments() {
        Document doc = buildDocument("exam schedule 2024 CSE department");
        when(mockRepo.searchByKeyword(anyString(), any()))
                .thenReturn(new PageImpl<>(List.of(doc)));

        DocumentSearchRequest request = buildRequest("exam", null, 0, 10);
        DocumentSearchResponse response = service.search(request);

        assertThat(response.getResults()).hasSize(1);
        assertThat(response.getTotalElements()).isEqualTo(1);
        assertThat(response.getKeyword()).isEqualTo("exam");
        assertThat(response.getCurrentPage()).isEqualTo(0);
    }

    @Test
    @DisplayName("returns empty results when no documents match")
    void returnsEmptyResults() {
        when(mockRepo.searchByKeyword(anyString(), any()))
                .thenReturn(new PageImpl<>(List.of()));

        DocumentSearchRequest request = buildRequest("zzznomatch", null, 0, 10);
        DocumentSearchResponse response = service.search(request);

        assertThat(response.getResults()).isEmpty();
        assertThat(response.getTotalElements()).isEqualTo(0);
    }

    // -------------------------------------------------------------------------
    // Department filter
    // -------------------------------------------------------------------------

    @Test
    @DisplayName("delegates to department-filtered query when department is provided")
    void usesDepartmentFilter() {
        Document doc = buildDocument("circular notice");
        doc.setDepartment("Computer Science");

        when(mockRepo.searchByKeywordAndDepartment(anyString(), eq("Computer Science"), any()))
                .thenReturn(new PageImpl<>(List.of(doc)));

        DocumentSearchRequest request = buildRequest("circular", "Computer Science", 0, 10);
        DocumentSearchResponse response = service.search(request);

        assertThat(response.getResults()).hasSize(1);
    }

    // -------------------------------------------------------------------------
    // Pagination
    // -------------------------------------------------------------------------

    @Test
    @DisplayName("respects pagination parameters")
    void respectsPagination() {
        List<Document> docs = List.of(buildDocument("doc1"), buildDocument("doc2"));
        when(mockRepo.searchByKeyword(anyString(), eq(PageRequest.of(1, 5))))
                .thenReturn(new PageImpl<>(docs, PageRequest.of(1, 5), 12));

        DocumentSearchRequest request = buildRequest("doc", null, 1, 5);
        DocumentSearchResponse response = service.search(request);

        assertThat(response.getCurrentPage()).isEqualTo(1);
        assertThat(response.getPageSize()).isEqualTo(5);
        assertThat(response.getTotalElements()).isEqualTo(12);
        assertThat(response.getTotalPages()).isEqualTo(3);
    }

    // -------------------------------------------------------------------------
    // Text preview
    // -------------------------------------------------------------------------

    @Test
    @DisplayName("builds text preview from extracted text")
    void buildsTextPreview() {
        Document doc = buildDocument("short content");
        doc.setExtractedText("This is the extracted text from a PDF document about examinations.");

        when(mockRepo.searchByKeyword(anyString(), any()))
                .thenReturn(new PageImpl<>(List.of(doc)));

        DocumentSearchResponse response = service.search(buildRequest("exam", null, 0, 10));

        assertThat(response.getResults().get(0).getTextPreview())
                .contains("extracted text from a PDF");
    }

    @Test
    @DisplayName("falls back to OCR text for preview when extracted text is absent")
    void fallsBackToOcrTextForPreview() {
        Document doc = buildDocument("scanned notice");
        doc.setExtractedText(null);
        doc.setOcrText("Text obtained from OCR processing of a scanned image.");

        when(mockRepo.searchByKeyword(anyString(), any()))
                .thenReturn(new PageImpl<>(List.of(doc)));

        DocumentSearchResponse response = service.search(buildRequest("notice", null, 0, 10));

        assertThat(response.getResults().get(0).getTextPreview())
                .contains("OCR processing");
    }

    // -------------------------------------------------------------------------
    // Helpers
    // -------------------------------------------------------------------------

    private DocumentSearchRequest buildRequest(String keyword, String dept, int page, int size) {
        DocumentSearchRequest req = new DocumentSearchRequest();
        req.setKeyword(keyword);
        req.setDepartment(dept);
        req.setPage(page);
        req.setSize(size);
        return req;
    }

    private Document buildDocument(String title) {
        Document doc = new Document();
        doc.setDocumentUuid(UUID.randomUUID().toString());
        doc.setTitle(title);
        doc.setOriginalFilename(title.replace(" ", "_") + ".pdf");
        doc.setStoredFilename(UUID.randomUUID() + ".pdf");
        doc.setFilePath("uploads/" + UUID.randomUUID() + ".pdf");
        doc.setMimeType("application/pdf");
        doc.setFileExtension("pdf");
        doc.setFileSizeBytes(1024L);
        doc.setExtractionStatus(ExtractionStatus.COMPLETED);
        doc.setOcrStatus(OcrStatus.NOT_REQUIRED);
        return doc;
    }
}
