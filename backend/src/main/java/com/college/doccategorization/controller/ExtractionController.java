package com.college.doccategorization.controller;

import com.college.doccategorization.dto.DocumentSummaryDto;
import com.college.doccategorization.entity.Document;
import com.college.doccategorization.service.DocumentStorageService;
import com.college.doccategorization.service.OcrOrchestrationService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

/**
 * REST controller that triggers the text extraction / OCR pipeline
 * for an already-stored document.
 *
 * <p>This endpoint is intended for internal use or admin operations — it
 * does not handle file upload itself. Upload is Member 1's responsibility.
 * After Member 1 saves a file and creates the {@link Document} record,
 * they can either call this endpoint or invoke
 * {@link OcrOrchestrationService#processDocument(Document)} directly.</p>
 *
 * <pre>
 * POST /api/v1/documents/{uuid}/extract
 * </pre>
 */
@RestController
@RequestMapping("/api/v1/documents")
@CrossOrigin(origins = "*")
public class ExtractionController {

    private final DocumentStorageService    documentStorageService;
    private final OcrOrchestrationService   ocrOrchestrationService;

    public ExtractionController(DocumentStorageService documentStorageService,
                                OcrOrchestrationService ocrOrchestrationService) {
        this.documentStorageService  = documentStorageService;
        this.ocrOrchestrationService = ocrOrchestrationService;
    }

    /**
     * Triggers the extraction/OCR pipeline for the document identified by
     * {@code uuid}. The pipeline runs synchronously and the updated document
     * metadata is returned.
     *
     * <p><strong>Integration note for Member 1 (upload):</strong><br>
     * You may call this endpoint after saving a document, or call
     * {@code OcrOrchestrationService.processDocument(document)} directly
     * in your upload service to avoid an extra HTTP round-trip.</p>
     */
    @PostMapping("/{uuid}/extract")
    public ResponseEntity<DocumentSummaryDto> triggerExtraction(@PathVariable String uuid) {
        Document document = documentStorageService.findDocument(uuid);
        ocrOrchestrationService.processDocument(document);
        // Reload to get updated status after pipeline ran
        Document updated = documentStorageService.findDocument(uuid);
        return ResponseEntity.ok(DocumentSummaryDto.from(updated));
    }
}
