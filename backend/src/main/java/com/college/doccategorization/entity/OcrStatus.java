package com.college.doccategorization.entity;

/**
 * Lifecycle states for the Google Cloud Vision OCR pipeline.
 *
 * <ul>
 *   <li>{@code NOT_REQUIRED} – Document is text-based; OCR not needed.</li>
 *   <li>{@code PENDING}      – OCR queued but not yet attempted.</li>
 *   <li>{@code COMPLETED}    – OCR text successfully retrieved and stored.</li>
 *   <li>{@code FAILED}       – OCR attempted but produced an error.
 *                              See {@code Document.ocrError} for details.</li>
 * </ul>
 */
public enum OcrStatus {
    NOT_REQUIRED,
    PENDING,
    COMPLETED,
    FAILED
}
