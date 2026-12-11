package com.college.doccategorization.dto;

import com.college.doccategorization.entity.ExtractionStatus;
import com.college.doccategorization.entity.OcrStatus;

/**
 * Internal result object returned by {@code TextExtractionService} and
 * {@code OcrOrchestrationService} after processing a document.
 *
 * <p>Not serialised to JSON — used only within the Spring Boot service layer.</p>
 */
public class ExtractionResultDto {

    private String extractedText;
    private ExtractionStatus extractionStatus;
    private String extractionError;

    private String ocrText;
    private OcrStatus ocrStatus;
    private String ocrError;

    // -------------------------------------------------------------------------
    // Static factories
    // -------------------------------------------------------------------------

    public static ExtractionResultDto extractionSuccess(String text) {
        ExtractionResultDto r = new ExtractionResultDto();
        r.extractedText    = text;
        r.extractionStatus = ExtractionStatus.COMPLETED;
        r.ocrStatus        = OcrStatus.NOT_REQUIRED;
        return r;
    }

    public static ExtractionResultDto extractionFailure(String error) {
        ExtractionResultDto r = new ExtractionResultDto();
        r.extractionStatus = ExtractionStatus.FAILED;
        r.extractionError  = error;
        r.ocrStatus        = OcrStatus.NOT_REQUIRED;
        return r;
    }

    public static ExtractionResultDto extractionNotRequired() {
        ExtractionResultDto r = new ExtractionResultDto();
        r.extractionStatus = ExtractionStatus.NOT_REQUIRED;
        r.ocrStatus        = OcrStatus.NOT_REQUIRED;
        return r;
    }

    public static ExtractionResultDto ocrSuccess(String ocrText) {
        ExtractionResultDto r = new ExtractionResultDto();
        r.extractionStatus = ExtractionStatus.NOT_REQUIRED;
        r.ocrText          = ocrText;
        r.ocrStatus        = OcrStatus.COMPLETED;
        return r;
    }

    public static ExtractionResultDto ocrFailure(String error) {
        ExtractionResultDto r = new ExtractionResultDto();
        r.extractionStatus = ExtractionStatus.NOT_REQUIRED;
        r.ocrStatus        = OcrStatus.FAILED;
        r.ocrError         = error;
        return r;
    }

    // -------------------------------------------------------------------------
    // Getters and setters
    // -------------------------------------------------------------------------

    public String getExtractedText() { return extractedText; }
    public void setExtractedText(String extractedText) { this.extractedText = extractedText; }

    public ExtractionStatus getExtractionStatus() { return extractionStatus; }
    public void setExtractionStatus(ExtractionStatus extractionStatus) { this.extractionStatus = extractionStatus; }

    public String getExtractionError() { return extractionError; }
    public void setExtractionError(String extractionError) { this.extractionError = extractionError; }

    public String getOcrText() { return ocrText; }
    public void setOcrText(String ocrText) { this.ocrText = ocrText; }

    public OcrStatus getOcrStatus() { return ocrStatus; }
    public void setOcrStatus(OcrStatus ocrStatus) { this.ocrStatus = ocrStatus; }

    public String getOcrError() { return ocrError; }
    public void setOcrError(String ocrError) { this.ocrError = ocrError; }
}
