package com.college.doccategorization.controller;

import com.college.doccategorization.dto.DocumentResponse;
import com.college.doccategorization.dto.UploadResponse;
import com.college.doccategorization.service.DocumentService;
import org.springframework.core.io.Resource;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;
import java.util.Map;

/**
 * REST API for document upload, listing, retrieval, download and deletion.
 */
@RestController
@RequestMapping("/api/documents")
public class DocumentController {

    private final DocumentService documentService;

    public DocumentController(DocumentService documentService) {
        this.documentService = documentService;
    }

    /** Upload a single document. */
    @PostMapping(value = "/upload", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<UploadResponse> upload(@RequestParam("file") MultipartFile file) {
        UploadResponse response = new UploadResponse();
        response.setStatus("SUCCESS");
        response.setMessage("Document uploaded successfully.");
        response.setDocument(documentService.upload(file));
        return ResponseEntity.ok(response);
    }

    /** Upload several documents at once. */
    @PostMapping(value = "/upload-multiple", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<UploadResponse> uploadMultiple(@RequestParam("files") MultipartFile[] files) {
        UploadResponse result = documentService.uploadMultiple(files);
        return ResponseEntity.ok(result);
    }

    /** List all uploaded documents. */
    @GetMapping
    public ResponseEntity<List<DocumentResponse>> getAll() {
        return ResponseEntity.ok(documentService.getAll());
    }

    /** Retrieve one document's metadata. */
    @GetMapping("/{id}")
    public ResponseEntity<DocumentResponse> getById(@PathVariable Long id) {
        return ResponseEntity.ok(documentService.getById(id));
    }

    /** Download the stored file. */
    @GetMapping("/{id}/download")
    public ResponseEntity<Resource> download(@PathVariable Long id) {
        DocumentService.StoredFile storedFile = documentService.download(id);
        return ResponseEntity.ok()
                .contentType(MediaType.APPLICATION_OCTET_STREAM)
                .header(HttpHeaders.CONTENT_DISPOSITION,
                        "attachment; filename=\"" + sanitizeHeaderFilename(storedFile.filename()) + "\"")
                .body(storedFile.resource());
    }

    /** Delete the document and its file. */
    @DeleteMapping("/{id}")
    public ResponseEntity<Map<String, Object>> delete(@PathVariable Long id) {
        documentService.delete(id);
        return ResponseEntity.ok(Map.of(
                "status", "SUCCESS",
                "message", "Document deleted successfully.",
                "id", id));
    }

    /**
     * Quotes and strips characters that would break the Content-Disposition
     * header (injection defence).
     */
    private String sanitizeHeaderFilename(String filename) {
        return filename.replaceAll("[\"\\\\\r\n]", "_");
    }
}
