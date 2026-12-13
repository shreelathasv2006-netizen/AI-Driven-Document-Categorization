package com.college.doccategorization.service;

import com.college.doccategorization.config.AppConfig;
import com.college.doccategorization.dto.ExtractionResultDto;
import com.college.doccategorization.entity.Document;
import com.college.doccategorization.entity.ExtractionStatus;
import com.college.doccategorization.entity.OcrStatus;
import com.college.doccategorization.repository.DocumentRepository;
import com.college.doccategorization.util.FileTypeDetector;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.FileSystemResource;
import org.springframework.http.*;
import org.springframework.stereotype.Service;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestTemplate;

import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Path;
import java.nio.file.Paths;

/**
 * Orchestrates the full extraction pipeline for a document:
 *
 * <ol>
 *   <li>Determine the document type (PDF, DOCX, image).</li>
 *   <li>For text-based PDFs and DOCX: run local extraction via
 *       {@link TextExtractionService}.</li>
 *   <li>For images and scanned PDFs (local extraction yielded insufficient text):
 *       call the Python FastAPI AI service OCR endpoint.</li>
 *   <li>Persist the results back to the {@code documents} table.</li>
 * </ol>
 */
@Service
public class OcrOrchestrationService {

    private static final Logger log = LoggerFactory.getLogger(OcrOrchestrationService.class);

    private final TextExtractionService textExtractionService;
    private final DocumentRepository    documentRepository;
    private final FileTypeDetector      fileTypeDetector;
    private final RestTemplate          restTemplate;
    private final String                aiServiceBaseUrl;
    private final String                storageRoot;

    public OcrOrchestrationService(
            TextExtractionService textExtractionService,
            DocumentRepository documentRepository,
            FileTypeDetector fileTypeDetector,
            RestTemplate restTemplate,
            AppConfig appConfig,
            @Value("${app.storage.root:./storage}") String storageRoot) {

        this.textExtractionService = textExtractionService;
        this.documentRepository    = documentRepository;
        this.fileTypeDetector      = fileTypeDetector;
        this.restTemplate          = restTemplate;
        this.aiServiceBaseUrl      = appConfig.getAiServiceBaseUrl();
        this.storageRoot           = storageRoot;
    }

    // -------------------------------------------------------------------------
    // Public API
    // -------------------------------------------------------------------------

    /**
     * Runs the full extraction pipeline for the given document and persists the
     * result. Called after a document has been saved to the database and its
     * file written to storage.
     *
     * @param document a managed {@link Document} entity; updated in-place
     */
    public void processDocument(Document document) {
        log.info("Starting extraction pipeline for document: {}", document.getDocumentUuid());

        Path filePath = resolveFilePath(document.getFilePath());
        File file = filePath.toFile();

        if (!file.exists()) {
            persistFailure(document, "File not found on storage: " + document.getFilePath());
            return;
        }

        String filename = document.getOriginalFilename();

        // --- Step 1: Attempt local extraction for PDFs and DOCX ---
        if (fileTypeDetector.isPdf(filename) || fileTypeDetector.isDocx(filename)) {
            try (InputStream is = new FileInputStream(file)) {
                ExtractionResultDto result = textExtractionService.extract(is, filename);

                if (result.getExtractionStatus() == ExtractionStatus.COMPLETED) {
                    // Local extraction succeeded
                    document.setExtractedText(result.getExtractedText());
                    document.setExtractionStatus(ExtractionStatus.COMPLETED);
                    document.setOcrStatus(OcrStatus.NOT_REQUIRED);
                    documentRepository.save(document);
                    log.info("Local extraction completed for {}", document.getDocumentUuid());
                    return;
                }

                if (result.getExtractionStatus() == ExtractionStatus.FAILED) {
                    // Hard failure — not a scanned PDF, something went wrong
                    persistFailure(document, result.getExtractionError());
                    return;
                }

                // NOT_REQUIRED: PDF had insufficient text — treat as scanned, fall through to OCR
                log.info("PDF '{}' insufficient text; routing to OCR.", document.getDocumentUuid());
                document.setExtractionStatus(ExtractionStatus.NOT_REQUIRED);

            } catch (IOException e) {
                persistFailure(document, "Could not open file for extraction: " + e.getMessage());
                return;
            }
        } else {
            // Image file — local extraction does not apply
            document.setExtractionStatus(ExtractionStatus.NOT_REQUIRED);
        }

        // --- Step 2: Call OCR endpoint on the Python AI service ---
        ExtractionResultDto ocrResult = callOcrService(file, filename);
        applyOcrResult(document, ocrResult);
        documentRepository.save(document);
    }

    // -------------------------------------------------------------------------
    // Private helpers
    // -------------------------------------------------------------------------

    /**
     * Calls {@code POST /api/v1/ocr/extract} on the Python FastAPI service.
     * Sends the file as multipart/form-data.
     */
    private ExtractionResultDto callOcrService(File file, String filename) {
        String url = aiServiceBaseUrl + "/api/v1/ocr/extract";
        log.debug("Calling OCR service: POST {}", url);

        try {
            HttpHeaders headers = new HttpHeaders();
            headers.setContentType(MediaType.MULTIPART_FORM_DATA);

            MultiValueMap<String, Object> body = new LinkedMultiValueMap<>();
            body.add("file", new FileSystemResource(file));

            HttpEntity<MultiValueMap<String, Object>> request = new HttpEntity<>(body, headers);
            ResponseEntity<OcrServiceResponse> response =
                    restTemplate.postForEntity(url, request, OcrServiceResponse.class);

            if (response.getStatusCode().is2xxSuccessful() && response.getBody() != null) {
                OcrServiceResponse ocrBody = response.getBody();
                if (ocrBody.getText() != null && !ocrBody.getText().isBlank()) {
                    return ExtractionResultDto.ocrSuccess(ocrBody.getText());
                }
                return ExtractionResultDto.ocrFailure("OCR returned no text for: " + filename);
            }

            return ExtractionResultDto.ocrFailure(
                    "OCR service returned status: " + response.getStatusCode());

        } catch (ResourceAccessException e) {
            log.warn("OCR service unavailable at {}: {}", url, e.getMessage());
            return ExtractionResultDto.ocrFailure(
                    "OCR service is unavailable. Configure AI_SERVICE_URL and ensure the service is running.");
        } catch (Exception e) {
            log.error("Unexpected OCR service error for '{}': {}", filename, e.getMessage(), e);
            return ExtractionResultDto.ocrFailure("OCR call failed: " + e.getMessage());
        }
    }

    private void applyOcrResult(Document document, ExtractionResultDto result) {
        document.setOcrStatus(result.getOcrStatus());
        if (result.getOcrStatus() == OcrStatus.COMPLETED) {
            document.setOcrText(result.getOcrText());
            log.info("OCR completed for {}", document.getDocumentUuid());
        } else {
            document.setOcrError(result.getOcrError());
            log.warn("OCR failed for {}: {}", document.getDocumentUuid(), result.getOcrError());
        }
    }

    private void persistFailure(Document document, String error) {
        document.setExtractionStatus(ExtractionStatus.FAILED);
        document.setExtractionError(error);
        document.setOcrStatus(OcrStatus.NOT_REQUIRED);
        documentRepository.save(document);
        log.error("Extraction pipeline failed for {}: {}", document.getDocumentUuid(), error);
    }

    private Path resolveFilePath(String relativePath) {
        return Paths.get(storageRoot).resolve(relativePath).normalize();
    }

    // -------------------------------------------------------------------------
    // Inner class: JSON response shape from FastAPI OCR endpoint
    // -------------------------------------------------------------------------

    /**
     * Maps the JSON response body from {@code POST /api/v1/ocr/extract}.
     * Must match the Pydantic schema in {@code ai-service/app/schemas/ocr_schemas.py}.
     */
    public static class OcrServiceResponse {
        private String text;
        private String status;
        private String error;

        public String getText() { return text; }
        public void setText(String text) { this.text = text; }

        public String getStatus() { return status; }
        public void setStatus(String status) { this.status = status; }

        public String getError() { return error; }
        public void setError(String error) { this.error = error; }
    }
}
