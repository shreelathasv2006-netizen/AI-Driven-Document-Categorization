package com.college.doccategorization;

import com.college.doccategorization.config.AppConfig;
import com.college.doccategorization.entity.Document;
import com.college.doccategorization.entity.ExtractionStatus;
import com.college.doccategorization.entity.OcrStatus;
import com.college.doccategorization.repository.DocumentRepository;
import com.college.doccategorization.service.OcrOrchestrationService;
import com.college.doccategorization.service.TextExtractionService;
import com.college.doccategorization.util.FileTypeDetector;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestTemplate;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

/**
 * Unit tests for OcrOrchestrationService.
 *
 * The FastAPI OCR endpoint is mocked via RestTemplate so no live Google
 * Cloud credentials are needed.
 */
class OcrOrchestrationServiceTest {

    @TempDir
    Path tempDir;

    private DocumentRepository      mockRepo;
    private RestTemplate            mockRestTemplate;
    private OcrOrchestrationService service;

    @BeforeEach
    void setUp() {
        mockRepo         = mock(DocumentRepository.class);
        mockRestTemplate = mock(RestTemplate.class);

        AppConfig appConfig = mock(AppConfig.class);
        when(appConfig.getAiServiceBaseUrl()).thenReturn("http://localhost:9999");

        TextExtractionService textExtractionService =
                new TextExtractionService(new FileTypeDetector());

        service = new OcrOrchestrationService(
                textExtractionService,
                mockRepo,
                new FileTypeDetector(),
                mockRestTemplate,
                appConfig,
                tempDir.toString()
        );

        when(mockRepo.save(any())).thenAnswer(inv -> inv.getArgument(0));
    }

    // -------------------------------------------------------------------------
    // Image files → OCR
    // -------------------------------------------------------------------------

    @Test
    @DisplayName("image files are routed directly to the OCR service")
    void imageRoutesToOcr() throws IOException {
        Path imageFile = tempDir.resolve("test.jpg");
        Files.writeString(imageFile, "fake image bytes");

        Document doc = buildDocument("test.jpg", "test.jpg");

        mockOcrServiceResponse("Extracted text from image via Google Vision OCR.");

        service.processDocument(doc);

        assertThat(doc.getOcrStatus()).isEqualTo(OcrStatus.COMPLETED);
        assertThat(doc.getOcrText()).contains("Google Vision");
        assertThat(doc.getExtractionStatus()).isEqualTo(ExtractionStatus.NOT_REQUIRED);
    }

    // -------------------------------------------------------------------------
    // OCR service unavailable
    // -------------------------------------------------------------------------

    @Test
    @DisplayName("handles OCR service being unavailable gracefully")
    void ocrServiceUnavailable() throws IOException {
        Path imageFile = tempDir.resolve("scan.png");
        Files.writeString(imageFile, "fake png");

        Document doc = buildDocument("scan.png", "scan.png");

        when(mockRestTemplate.postForEntity(anyString(), any(), eq(OcrOrchestrationService.OcrServiceResponse.class)))
                .thenThrow(new ResourceAccessException("Connection refused"));

        service.processDocument(doc);

        assertThat(doc.getOcrStatus()).isEqualTo(OcrStatus.FAILED);
        assertThat(doc.getOcrError()).contains("unavailable");
    }

    // -------------------------------------------------------------------------
    // Missing file
    // -------------------------------------------------------------------------

    @Test
    @DisplayName("marks document as failed when file is missing on disk")
    void missingFileMarksAsFailed() {
        Document doc = buildDocument("missing.pdf", "missing.pdf"); // file not created in tempDir

        service.processDocument(doc);

        assertThat(doc.getExtractionStatus()).isEqualTo(ExtractionStatus.FAILED);
        assertThat(doc.getExtractionError()).contains("File not found");
    }

    // -------------------------------------------------------------------------
    // Helpers
    // -------------------------------------------------------------------------

    @SuppressWarnings("unchecked")
    private void mockOcrServiceResponse(String text) {
        OcrOrchestrationService.OcrServiceResponse body =
                new OcrOrchestrationService.OcrServiceResponse();
        body.setText(text);
        body.setStatus("success");

        org.springframework.http.ResponseEntity<OcrOrchestrationService.OcrServiceResponse> responseEntity =
                org.springframework.http.ResponseEntity.ok(body);

        when(mockRestTemplate.postForEntity(
                anyString(), any(),
                eq(OcrOrchestrationService.OcrServiceResponse.class)))
                .thenReturn(responseEntity);
    }

    private Document buildDocument(String originalFilename, String filePath) {
        Document doc = new Document();
        doc.setDocumentUuid(UUID.randomUUID().toString());
        doc.setOriginalFilename(originalFilename);
        doc.setStoredFilename(UUID.randomUUID() + "." + originalFilename.substring(originalFilename.lastIndexOf('.') + 1));
        doc.setFilePath(filePath);    // relative to tempDir
        doc.setTitle(originalFilename);
        doc.setMimeType("application/octet-stream");
        doc.setFileExtension(originalFilename.substring(originalFilename.lastIndexOf('.') + 1));
        doc.setExtractionStatus(ExtractionStatus.PENDING);
        doc.setOcrStatus(OcrStatus.NOT_REQUIRED);
        return doc;
    }
}
