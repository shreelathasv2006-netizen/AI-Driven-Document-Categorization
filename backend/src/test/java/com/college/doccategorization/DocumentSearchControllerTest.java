package com.college.doccategorization;

import com.college.doccategorization.dto.DocumentSearchResponse;
import com.college.doccategorization.dto.DocumentSummaryDto;
import com.college.doccategorization.service.DocumentSearchService;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

import java.util.List;

import static org.hamcrest.Matchers.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/**
 * Web layer slice tests for DocumentSearchController.
 *
 * Uses @SpringBootTest + @AutoConfigureMockMvc with the "test" profile
 * (H2 in-memory DB, no live MySQL required).
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class DocumentSearchControllerTest {

    @Autowired
    MockMvc mockMvc;

    @MockBean
    DocumentSearchService documentSearchService;

    // -------------------------------------------------------------------------
    // Valid search
    // -------------------------------------------------------------------------

    @Test
    @DisplayName("GET /api/v1/documents/search returns 200 with results")
    void searchReturns200WithResults() throws Exception {
        DocumentSummaryDto dto = new DocumentSummaryDto();
        dto.setDocumentUuid("abc-123");
        dto.setTitle("Exam Schedule 2024");
        dto.setFileExtension("pdf");
        dto.setTextPreview("Semester examination timetable for CSE department.");

        when(documentSearchService.search(any())).thenReturn(
                DocumentSearchResponse.of(List.of(dto), 1, 1, 0, 10, "exam"));

        mockMvc.perform(get("/api/v1/documents/search").param("keyword", "exam"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.keyword").value("exam"))
                .andExpect(jsonPath("$.totalElements").value(1))
                .andExpect(jsonPath("$.results[0].documentUuid").value("abc-123"))
                .andExpect(jsonPath("$.results[0].title").value("Exam Schedule 2024"));
    }

    @Test
    @DisplayName("GET /api/v1/documents/search returns empty results without error")
    void searchReturnsEmptyList() throws Exception {
        when(documentSearchService.search(any())).thenReturn(
                DocumentSearchResponse.of(List.of(), 0, 0, 0, 10, "noresult"));

        mockMvc.perform(get("/api/v1/documents/search").param("keyword", "noresult"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(0))
                .andExpect(jsonPath("$.results").isEmpty());
    }

    // -------------------------------------------------------------------------
    // Validation
    // -------------------------------------------------------------------------

    @Test
    @DisplayName("GET /api/v1/documents/search returns 400 when keyword is blank")
    void missingKeywordReturns400() throws Exception {
        mockMvc.perform(get("/api/v1/documents/search").param("keyword", ""))
                .andExpect(status().isBadRequest());
    }

    @Test
    @DisplayName("GET /api/v1/documents/search returns 400 when keyword is too short")
    void shortKeywordReturns400() throws Exception {
        mockMvc.perform(get("/api/v1/documents/search").param("keyword", "a"))
                .andExpect(status().isBadRequest());
    }

    @Test
    @DisplayName("GET /api/v1/documents/search returns 400 when keyword is missing")
    void noKeywordReturns400() throws Exception {
        mockMvc.perform(get("/api/v1/documents/search"))
                .andExpect(status().isBadRequest());
    }

    @Test
    @DisplayName("GET /api/v1/documents/search returns 400 when page size exceeds maximum")
    void oversizedPageReturns400() throws Exception {
        mockMvc.perform(get("/api/v1/documents/search")
                        .param("keyword", "test")
                        .param("size", "100"))
                .andExpect(status().isBadRequest());
    }

    // -------------------------------------------------------------------------
    // Pagination
    // -------------------------------------------------------------------------

    @Test
    @DisplayName("GET /api/v1/documents/search accepts valid pagination parameters")
    void acceptsValidPagination() throws Exception {
        when(documentSearchService.search(any())).thenReturn(
                DocumentSearchResponse.of(List.of(), 0, 0, 2, 20, "notice"));

        mockMvc.perform(get("/api/v1/documents/search")
                        .param("keyword", "notice")
                        .param("page", "2")
                        .param("size", "20"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.currentPage").value(2))
                .andExpect(jsonPath("$.pageSize").value(20));
    }
}
