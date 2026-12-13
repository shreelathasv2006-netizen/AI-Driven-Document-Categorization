package com.college.doccategorization;

import com.college.doccategorization.dto.ExtractionResultDto;
import com.college.doccategorization.entity.ExtractionStatus;
import com.college.doccategorization.entity.OcrStatus;
import com.college.doccategorization.service.TextExtractionService;
import com.college.doccategorization.util.FileTypeDetector;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.PDPageContentStream;
import org.apache.pdfbox.pdmodel.font.PDType1Font;
import org.apache.pdfbox.pdmodel.font.Standard14Fonts;
import org.apache.poi.xwpf.usermodel.XWPFDocument;
import org.apache.poi.xwpf.usermodel.XWPFParagraph;
import org.apache.poi.xwpf.usermodel.XWPFRun;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for TextExtractionService.
 *
 * Uses in-memory PDFBox and Apache POI documents as fixtures so no files
 * are needed on disk and tests run in any environment.
 */
class TextExtractionServiceTest {

    private TextExtractionService service;

    @BeforeEach
    void setUp() {
        service = new TextExtractionService(new FileTypeDetector());
    }

    // -------------------------------------------------------------------------
    // PDF extraction
    // -------------------------------------------------------------------------

    @Test
    @DisplayName("extracts text from a text-based PDF")
    void extractsTextFromPdf() throws IOException {
        byte[] pdfBytes = buildTextPdf("Hello from PDFBox. This is a test document for the college system.");
        ExtractionResultDto result = service.extract(new ByteArrayInputStream(pdfBytes), "test.pdf");

        assertThat(result.getExtractionStatus()).isEqualTo(ExtractionStatus.COMPLETED);
        assertThat(result.getExtractedText()).contains("Hello from PDFBox");
        assertThat(result.getOcrStatus()).isEqualTo(OcrStatus.NOT_REQUIRED);
        assertThat(result.getExtractionError()).isNull();
    }

    @Test
    @DisplayName("returns NOT_REQUIRED for a PDF with insufficient text (scanned PDF path)")
    void scannedPdfRoutesToOcr() throws IOException {
        // A PDF with almost no selectable text simulates a scanned document
        byte[] pdfBytes = buildTextPdf("Hi"); // below MIN_TEXT_LENGTH
        ExtractionResultDto result = service.extract(new ByteArrayInputStream(pdfBytes), "scan.pdf");

        assertThat(result.getExtractionStatus()).isEqualTo(ExtractionStatus.NOT_REQUIRED);
    }

    @Test
    @DisplayName("returns failure for a corrupted PDF stream")
    void corruptedPdfReturnsFailure() {
        byte[] garbage = "this is not a pdf".getBytes();
        ExtractionResultDto result = service.extract(new ByteArrayInputStream(garbage), "bad.pdf");

        assertThat(result.getExtractionStatus()).isEqualTo(ExtractionStatus.FAILED);
        assertThat(result.getExtractionError()).isNotBlank();
    }

    // -------------------------------------------------------------------------
    // DOCX extraction
    // -------------------------------------------------------------------------

    @Test
    @DisplayName("extracts text from a DOCX document")
    void extractsTextFromDocx() throws IOException {
        byte[] docxBytes = buildTextDocx("College circular dated 2024. Exam schedule notice.");
        ExtractionResultDto result = service.extract(new ByteArrayInputStream(docxBytes), "notice.docx");

        assertThat(result.getExtractionStatus()).isEqualTo(ExtractionStatus.COMPLETED);
        assertThat(result.getExtractedText()).contains("College circular");
        assertThat(result.getOcrStatus()).isEqualTo(OcrStatus.NOT_REQUIRED);
    }

    @Test
    @DisplayName("returns failure for a DOCX with no meaningful text")
    void emptyDocxReturnsFailure() throws IOException {
        byte[] docxBytes = buildTextDocx("hi"); // below MIN_TEXT_LENGTH
        ExtractionResultDto result = service.extract(new ByteArrayInputStream(docxBytes), "empty.docx");

        assertThat(result.getExtractionStatus()).isEqualTo(ExtractionStatus.FAILED);
    }

    @Test
    @DisplayName("returns corrupted DOCX failure gracefully")
    void corruptedDocxReturnsFailure() {
        byte[] garbage = "not a docx at all".getBytes();
        ExtractionResultDto result = service.extract(new ByteArrayInputStream(garbage), "bad.docx");

        assertThat(result.getExtractionStatus()).isEqualTo(ExtractionStatus.FAILED);
        assertThat(result.getExtractionError()).isNotBlank();
    }

    // -------------------------------------------------------------------------
    // Image files (should return NOT_REQUIRED — goes to OCR)
    // -------------------------------------------------------------------------

    @Test
    @DisplayName("returns NOT_REQUIRED for image files")
    void imageFileRoutesToOcr() {
        ExtractionResultDto result = service.extract(
                new ByteArrayInputStream(new byte[]{1, 2, 3}), "photo.jpg");

        assertThat(result.getExtractionStatus()).isEqualTo(ExtractionStatus.NOT_REQUIRED);
    }

    // -------------------------------------------------------------------------
    // Edge cases
    // -------------------------------------------------------------------------

    @Test
    @DisplayName("returns failure for null input stream")
    void nullStreamReturnsFailure() {
        ExtractionResultDto result = service.extract(null, "test.pdf");
        assertThat(result.getExtractionStatus()).isEqualTo(ExtractionStatus.FAILED);
    }

    @Test
    @DisplayName("returns failure for blank filename")
    void blankFilenameReturnsFailure() {
        ExtractionResultDto result = service.extract(new ByteArrayInputStream(new byte[0]), "");
        assertThat(result.getExtractionStatus()).isEqualTo(ExtractionStatus.FAILED);
    }

    @Test
    @DisplayName("returns failure for unsupported file type")
    void unsupportedTypeReturnsFailure() {
        ExtractionResultDto result = service.extract(
                new ByteArrayInputStream(new byte[]{1, 2}), "data.xlsx");
        assertThat(result.getExtractionStatus()).isEqualTo(ExtractionStatus.FAILED);
        assertThat(result.getExtractionError()).contains("Unsupported file type");
    }

    // -------------------------------------------------------------------------
    // Test fixture builders
    // -------------------------------------------------------------------------

    private byte[] buildTextPdf(String text) throws IOException {
        try (PDDocument doc = new PDDocument();
             ByteArrayOutputStream out = new ByteArrayOutputStream()) {

            PDPage page = new PDPage();
            doc.addPage(page);

            try (PDPageContentStream cs = new PDPageContentStream(doc, page)) {
                cs.beginText();
                cs.setFont(new PDType1Font(Standard14Fonts.FontName.HELVETICA), 12);
                cs.newLineAtOffset(50, 700);
                cs.showText(text);
                cs.endText();
            }

            doc.save(out);
            return out.toByteArray();
        }
    }

    private byte[] buildTextDocx(String text) throws IOException {
        try (XWPFDocument doc = new XWPFDocument();
             ByteArrayOutputStream out = new ByteArrayOutputStream()) {

            XWPFParagraph para = doc.createParagraph();
            XWPFRun run = para.createRun();
            run.setText(text);
            doc.write(out);
            return out.toByteArray();
        }
    }
}
