package com.college.doccategorization.util;

import org.springframework.stereotype.Component;

import java.util.Locale;
import java.util.Set;

/**
 * Detects document type from filename extension and MIME type.
 *
 * <p>Used by the extraction orchestration service to decide whether to
 * invoke PDFBox, Apache POI, or the Google Vision OCR pipeline.</p>
 */
@Component
public class FileTypeDetector {

    // Supported text-based extensions (local extraction)
    private static final Set<String> PDF_EXTENSIONS  = Set.of("pdf");
    private static final Set<String> DOCX_EXTENSIONS = Set.of("docx");

    // Supported image/scanned extensions (OCR via Google Vision)
    private static final Set<String> IMAGE_EXTENSIONS = Set.of("jpg", "jpeg", "png");

    // All supported extensions
    private static final Set<String> ALL_SUPPORTED = Set.of("pdf", "docx", "jpg", "jpeg", "png");

    /**
     * Returns the lower-case extension of the given filename without the dot.
     * Returns an empty string if no extension is found.
     */
    public String getExtension(String filename) {
        if (filename == null || !filename.contains(".")) return "";
        return filename.substring(filename.lastIndexOf('.') + 1).toLowerCase(Locale.ROOT);
    }

    public boolean isPdf(String filename) {
        return PDF_EXTENSIONS.contains(getExtension(filename));
    }

    public boolean isDocx(String filename) {
        return DOCX_EXTENSIONS.contains(getExtension(filename));
    }

    public boolean isImage(String filename) {
        return IMAGE_EXTENSIONS.contains(getExtension(filename));
    }

    public boolean isSupported(String filename) {
        return ALL_SUPPORTED.contains(getExtension(filename));
    }

    /**
     * Returns {@code true} when the file should be processed by OCR (Google Vision).
     * Images always go to OCR. PDFs go to OCR only when the caller determines
     * that local text extraction yielded no meaningful text.
     */
    public boolean requiresOcr(String filename) {
        return isImage(filename);
    }

    /**
     * Returns the MIME type inferred from the file extension.
     * Falls back to {@code application/octet-stream} for unknown types.
     */
    public String inferMimeType(String filename) {
        return switch (getExtension(filename)) {
            case "pdf"  -> "application/pdf";
            case "docx" -> "application/vnd.openxmlformats-officedocument.wordprocessingml.document";
            case "jpg",
                 "jpeg" -> "image/jpeg";
            case "png"  -> "image/png";
            default     -> "application/octet-stream";
        };
    }
}
