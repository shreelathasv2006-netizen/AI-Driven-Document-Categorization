package com.college.doccategorization.controller;

import com.college.doccategorization.dto.DocumentSummaryDto;
import com.college.doccategorization.entity.Document;
import com.college.doccategorization.service.DocumentStorageService;
import org.springframework.core.io.Resource;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

/**
 * REST controller for document viewing and downloading.
 *
 * <pre>
 * GET /api/v1/documents/{uuid}/view      – Stream file inline (for browser preview)
 * GET /api/v1/documents/{uuid}/download  – Stream file as attachment (force download)
 * GET /api/v1/documents/{uuid}           – Return document metadata as JSON
 * </pre>
 */
@RestController
@RequestMapping("/api/v1/documents")
@CrossOrigin(origins = "*")   // TODO (Member 3): restrict origins once auth is in place
public class DocumentViewController {

    private final DocumentStorageService documentStorageService;

    public DocumentViewController(DocumentStorageService documentStorageService) {
        this.documentStorageService = documentStorageService;
    }

    // -------------------------------------------------------------------------
    // Metadata endpoint
    // -------------------------------------------------------------------------

    /**
     * Returns document metadata as JSON. Does not return the file content.
     */
    @GetMapping("/{uuid}")
    public ResponseEntity<DocumentSummaryDto> getDocument(@PathVariable String uuid) {
        Document document = documentStorageService.findDocument(uuid);
        return ResponseEntity.ok(DocumentSummaryDto.from(document));
    }

    // -------------------------------------------------------------------------
    // View endpoint (inline streaming)
    // -------------------------------------------------------------------------

    /**
     * Streams the document file inline — suitable for in-browser preview.
     * The browser will render PDFs natively and display images.
     */
    @GetMapping("/{uuid}/view")
    public ResponseEntity<Resource> viewDocument(@PathVariable String uuid) {
        Document document = documentStorageService.findDocument(uuid);
        Resource resource = documentStorageService.loadAsResource(uuid);

        return ResponseEntity.ok()
                .contentType(resolveMediaType(document.getMimeType()))
                .header(HttpHeaders.CONTENT_DISPOSITION,
                        "inline; filename=\"" + sanitizeFilename(document.getOriginalFilename()) + "\"")
                .body(resource);
    }

    // -------------------------------------------------------------------------
    // Download endpoint (attachment)
    // -------------------------------------------------------------------------

    /**
     * Streams the document file as a downloadable attachment.
     * The browser will prompt a Save-As dialog.
     */
    @GetMapping("/{uuid}/download")
    public ResponseEntity<Resource> downloadDocument(@PathVariable String uuid) {
        Document document = documentStorageService.findDocument(uuid);
        Resource resource = documentStorageService.loadAsResource(uuid);

        return ResponseEntity.ok()
                .contentType(MediaType.APPLICATION_OCTET_STREAM)
                .header(HttpHeaders.CONTENT_DISPOSITION,
                        "attachment; filename=\"" + sanitizeFilename(document.getOriginalFilename()) + "\"")
                .body(resource);
    }

    // -------------------------------------------------------------------------
    // Private helpers
    // -------------------------------------------------------------------------

    private MediaType resolveMediaType(String mimeType) {
        try {
            return MediaType.parseMediaType(mimeType);
        } catch (Exception e) {
            return MediaType.APPLICATION_OCTET_STREAM;
        }
    }

    /**
     * Strips path separators and control characters from filenames before they
     * are placed into Content-Disposition headers.
     */
    private String sanitizeFilename(String filename) {
        if (filename == null) return "document";
        return filename
                .replaceAll("[/\\\\]", "_")     // path separators
                .replaceAll("[\\x00-\\x1F]", "") // control characters
                .strip();
    }
}
