package com.college.doccategorization.service;

import com.college.doccategorization.dto.ExtractionResultDto;
import com.college.doccategorization.util.FileTypeDetector;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.text.PDFTextStripper;
import org.apache.poi.xwpf.extractor.XWPFWordExtractor;
import org.apache.poi.xwpf.usermodel.XWPFDocument;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.io.InputStream;

/**
 * Extracts plain text from text-based documents using Apache PDFBox (PDF)
 * and Apache POI (DOCX).
 *
 * <p>This service handles <em>locally extractable</em> documents only. For
 * scanned documents and images, see {@link OcrOrchestrationService}.</p>
 *
 * <p>File streams are accepted rather than paths so the method can be called
 * with any source (filesystem, multipart upload buffer, test fixture) without
 * loading the entire file into a byte array first.</p>
 */
@Service
public class TextExtractionService {

    private static final Logger log = LoggerFactory.getLogger(TextExtractionService.class);

    /**
     * Minimum character count to consider extraction "successful".
     * PDFs that yield fewer characters are likely scanned and should be
     * forwarded to the OCR pipeline.
     */
    static final int MIN_TEXT_LENGTH = 20;

    private final FileTypeDetector fileTypeDetector;

    public TextExtractionService(FileTypeDetector fileTypeDetector) {
        this.fileTypeDetector = fileTypeDetector;
    }

    // -------------------------------------------------------------------------
    // Public API
    // -------------------------------------------------------------------------

    /**
     * Extracts text from a PDF or DOCX input stream.
     *
     * @param inputStream open stream of the document bytes; closed by this method
     * @param filename    original filename used to select the extraction strategy
     * @return an {@link ExtractionResultDto} describing the outcome
     */
    public ExtractionResultDto extract(InputStream inputStream, String filename) {
        if (inputStream == null) {
            return ExtractionResultDto.extractionFailure("Input stream is null");
        }
        if (filename == null || filename.isBlank()) {
            return ExtractionResultDto.extractionFailure("Filename is required to determine extraction strategy");
        }

        try {
            if (fileTypeDetector.isPdf(filename)) {
                return extractFromPdf(inputStream, filename);
            } else if (fileTypeDetector.isDocx(filename)) {
                return extractFromDocx(inputStream, filename);
            } else if (fileTypeDetector.isImage(filename)) {
                // Images don't go through local extraction; caller routes to OCR
                return ExtractionResultDto.extractionNotRequired();
            } else {
                return ExtractionResultDto.extractionFailure(
                        "Unsupported file type: " + fileTypeDetector.getExtension(filename));
            }
        } catch (Exception e) {
            log.error("Unexpected error extracting text from '{}': {}", filename, e.getMessage(), e);
            return ExtractionResultDto.extractionFailure("Unexpected extraction error: " + e.getMessage());
        }
    }

    // -------------------------------------------------------------------------
    // PDF extraction (Apache PDFBox)
    // -------------------------------------------------------------------------

    ExtractionResultDto extractFromPdf(InputStream inputStream, String filename) {
        log.debug("Extracting text from PDF: {}", filename);
        try (PDDocument document = org.apache.pdfbox.Loader.loadPDF(inputStream.readAllBytes())) {

            if (document.isEncrypted()) {
                return ExtractionResultDto.extractionFailure("PDF is encrypted and cannot be processed");
            }

            PDFTextStripper stripper = new PDFTextStripper();
            stripper.setSortByPosition(true);
            String text = stripper.getText(document);

            if (text == null || text.strip().length() < MIN_TEXT_LENGTH) {
                // Very little text found — this is likely a scanned PDF
                // Return NOT_REQUIRED so the caller can route to OCR
                log.debug("PDF '{}' yielded insufficient text ({} chars); likely scanned.",
                        filename, text == null ? 0 : text.strip().length());
                return ExtractionResultDto.extractionNotRequired();
            }

            log.debug("Extracted {} characters from PDF '{}'", text.length(), filename);
            return ExtractionResultDto.extractionSuccess(text.strip());

        } catch (IOException e) {
            log.warn("Failed to extract text from PDF '{}': {}", filename, e.getMessage());
            return ExtractionResultDto.extractionFailure("PDF extraction failed: " + e.getMessage());
        }
    }

    // -------------------------------------------------------------------------
    // DOCX extraction (Apache POI)
    // -------------------------------------------------------------------------

    ExtractionResultDto extractFromDocx(InputStream inputStream, String filename) {
        log.debug("Extracting text from DOCX: {}", filename);
        try (XWPFDocument docx = new XWPFDocument(inputStream);
             XWPFWordExtractor extractor = new XWPFWordExtractor(docx)) {

            String text = extractor.getText();

            if (text == null || text.strip().length() < MIN_TEXT_LENGTH) {
                log.debug("DOCX '{}' yielded insufficient text.", filename);
                return ExtractionResultDto.extractionFailure("Document appears to be empty or unreadable");
            }

            log.debug("Extracted {} characters from DOCX '{}'", text.length(), filename);
            return ExtractionResultDto.extractionSuccess(text.strip());

        } catch (IOException e) {
            log.warn("Failed to extract text from DOCX '{}': {}", filename, e.getMessage());
            return ExtractionResultDto.extractionFailure("DOCX extraction failed: " + e.getMessage());
        }
    }
}
