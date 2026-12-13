/**
 * Shared API client module.
 *
 * Centralises all fetch calls to the Spring Boot backend so each page script
 * does not need to manage base URLs, headers, or error parsing independently.
 *
 * Usage (ES module):
 *   import { searchDocuments, getDocument, getViewUrl, getDownloadUrl } from './api.js';
 */

'use strict';

// ---------------------------------------------------------------------------
// Configuration
// ---------------------------------------------------------------------------

const API_BASE_URL = 'http://localhost:8080/api/v1';

// ---------------------------------------------------------------------------
// Internal helpers
// ---------------------------------------------------------------------------

/**
 * Performs a fetch request and returns parsed JSON.
 * Throws an ApiError for non-2xx responses.
 *
 * @param {string} path   – URL path relative to API_BASE_URL
 * @param {RequestInit} [options] – fetch options
 * @returns {Promise<any>}
 */
async function apiFetch(path, options = {}) {
    const url = `${API_BASE_URL}${path}`;

    let response;
    try {
        response = await fetch(url, {
            headers: { 'Accept': 'application/json', ...options.headers },
            ...options,
        });
    } catch (networkError) {
        throw new ApiError(0, 'Network Error',
            'Could not reach the server. Check that the backend is running.');
    }

    if (!response.ok) {
        let errorBody;
        try {
            errorBody = await response.json();
        } catch {
            errorBody = { message: `HTTP ${response.status}` };
        }
        throw new ApiError(
            response.status,
            errorBody.error || 'Error',
            errorBody.message || `Request failed with status ${response.status}`,
            errorBody.fieldErrors || [],
        );
    }

    // 204 No Content
    if (response.status === 204) return null;

    return response.json();
}

// ---------------------------------------------------------------------------
// Public API surface
// ---------------------------------------------------------------------------

/**
 * Search documents by keyword with optional filters.
 *
 * @param {object} params
 * @param {string}   params.keyword    – required, 2–200 chars
 * @param {string}   [params.department] – optional department filter
 * @param {number}   [params.page]       – 0-based page index (default 0)
 * @param {number}   [params.size]       – page size, 1–50 (default 10)
 * @returns {Promise<DocumentSearchResponse>}
 */
export async function searchDocuments({ keyword, department, page = 0, size = 10 }) {
    const params = new URLSearchParams({ keyword, page, size });
    if (department) params.set('department', department);
    return apiFetch(`/documents/search?${params.toString()}`);
}

/**
 * Fetches document metadata by UUID.
 *
 * @param {string} uuid
 * @returns {Promise<DocumentSummaryDto>}
 */
export async function getDocument(uuid) {
    return apiFetch(`/documents/${encodeURIComponent(uuid)}`);
}

/**
 * Triggers the extraction/OCR pipeline for a stored document.
 * Called by admin tooling or after upload.
 *
 * @param {string} uuid
 * @returns {Promise<DocumentSummaryDto>}
 */
export async function triggerExtraction(uuid) {
    return apiFetch(`/documents/${encodeURIComponent(uuid)}/extract`, { method: 'POST' });
}

/**
 * Returns the full inline-view URL for a document.
 * @param {string} uuid
 */
export function getViewUrl(uuid) {
    return `${API_BASE_URL}/documents/${encodeURIComponent(uuid)}/view`;
}

/**
 * Returns the full download URL for a document.
 * @param {string} uuid
 */
export function getDownloadUrl(uuid) {
    return `${API_BASE_URL}/documents/${encodeURIComponent(uuid)}/download`;
}

// ---------------------------------------------------------------------------
// Error class
// ---------------------------------------------------------------------------

export class ApiError extends Error {
    /**
     * @param {number}   status
     * @param {string}   error
     * @param {string}   message
     * @param {string[]} [fieldErrors]
     */
    constructor(status, error, message, fieldErrors = []) {
        super(message);
        this.name        = 'ApiError';
        this.status      = status;
        this.error       = error;
        this.fieldErrors = fieldErrors;
    }
}
