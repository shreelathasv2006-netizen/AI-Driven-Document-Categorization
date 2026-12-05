package com.college.doccategorization.entity;

/**
 * Lifecycle states for the local text-extraction pipeline (PDFBox / Apache POI).
 *
 * <ul>
 *   <li>{@code PENDING}      – Document uploaded; extraction not yet attempted.</li>
 *   <li>{@code COMPLETED}    – Text successfully extracted and stored.</li>
 *   <li>{@code FAILED}       – Extraction attempted but produced an error.
 *                              See {@code Document.extractionError} for details.</li>
 *   <li>{@code NOT_REQUIRED} – File type does not support local extraction
 *                              (e.g. a plain image that goes directly to OCR).</li>
 * </ul>
 */
public enum ExtractionStatus {
    PENDING,
    COMPLETED,
    FAILED,
    NOT_REQUIRED
}
