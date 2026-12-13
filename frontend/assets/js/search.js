/**
 * Search page controller.
 *
 * Handles:
 *   - Search form submission and validation
 *   - Fetching paginated results from the Spring Boot API
 *   - Rendering document result cards
 *   - Loading, empty-result, and error states
 *   - Pagination controls
 *   - View and download actions
 */

'use strict';

import { searchDocuments, getViewUrl, getDownloadUrl, ApiError } from './api.js';

// ---------------------------------------------------------------------------
// DOM references (resolved once on DOMContentLoaded)
// ---------------------------------------------------------------------------

let searchForm, keywordInput, departmentInput, pageSizeSelect,
    searchBtn, btnLabel, btnSpinner,
    formError, resultsSection, resultsSummary,
    stateLoading, stateEmpty, emptyMessage,
    stateError, errorMessage, retryBtn,
    resultsList, pagination, toggleFiltersBtn, filtersPanel;

// ---------------------------------------------------------------------------
// State
// ---------------------------------------------------------------------------

let currentKeyword   = '';
let currentDepartment = '';
let currentPage      = 0;
let currentSize      = 10;
let totalPages       = 0;

// ---------------------------------------------------------------------------
// Initialise
// ---------------------------------------------------------------------------

document.addEventListener('DOMContentLoaded', () => {
    searchForm       = document.getElementById('search-form');
    keywordInput     = document.getElementById('search-keyword');
    departmentInput  = document.getElementById('filter-department');
    pageSizeSelect   = document.getElementById('filter-page-size');
    searchBtn        = document.getElementById('search-btn');
    btnLabel         = searchBtn.querySelector('.btn-label');
    btnSpinner       = searchBtn.querySelector('.btn-spinner');
    formError        = document.getElementById('form-error');
    resultsSection   = document.getElementById('results-section');
    resultsSummary   = document.getElementById('results-summary');
    stateLoading     = document.getElementById('state-loading');
    stateEmpty       = document.getElementById('state-empty');
    emptyMessage     = document.getElementById('empty-message');
    stateError       = document.getElementById('state-error');
    errorMessage     = document.getElementById('error-message');
    retryBtn         = document.getElementById('retry-btn');
    resultsList      = document.getElementById('results-list');
    pagination       = document.getElementById('pagination');
    toggleFiltersBtn = document.getElementById('toggle-filters');
    filtersPanel     = document.getElementById('filters-panel');

    // Restore search query from URL on page load (e.g. browser back)
    restoreFromUrl();

    searchForm.addEventListener('submit', handleSearchSubmit);
    retryBtn.addEventListener('click', () => runSearch(currentKeyword, currentDepartment, currentPage, currentSize));
    toggleFiltersBtn.addEventListener('click', toggleFilters);
});

// ---------------------------------------------------------------------------
// Event handlers
// ---------------------------------------------------------------------------

function handleSearchSubmit(event) {
    event.preventDefault();
    hideFormError();

    const keyword    = keywordInput.value.trim();
    const department = departmentInput ? departmentInput.value.trim() : '';
    const size       = pageSizeSelect ? parseInt(pageSizeSelect.value, 10) : 10;

    if (!keyword) {
        showFormError('Please enter a search keyword.');
        keywordInput.focus();
        return;
    }
    if (keyword.length < 2) {
        showFormError('Keyword must be at least 2 characters.');
        keywordInput.focus();
        return;
    }

    currentKeyword    = keyword;
    currentDepartment = department;
    currentSize       = size;
    currentPage       = 0;

    runSearch(keyword, department, 0, size);
}

// ---------------------------------------------------------------------------
// Core search execution
// ---------------------------------------------------------------------------

async function runSearch(keyword, department, page, size) {
    updateUrl(keyword, department, page, size);
    showLoading();

    try {
        const data = await searchDocuments({ keyword, department, page, size });
        currentPage  = data.currentPage;
        totalPages   = data.totalPages;

        if (data.results.length === 0) {
            showEmpty(keyword);
        } else {
            renderResults(data);
        }
    } catch (err) {
        showError(err);
    } finally {
        setSearchButtonLoading(false);
    }
}

// ---------------------------------------------------------------------------
// Rendering
// ---------------------------------------------------------------------------

function renderResults(data) {
    hideAllStates();
    resultsSection.hidden = false;
    resultsList.hidden    = false;

    // Summary bar
    const start = data.currentPage * data.pageSize + 1;
    const end   = Math.min(start + data.results.length - 1, data.totalElements);
    resultsSummary.textContent =
        `Showing ${start}–${end} of ${data.totalElements.toLocaleString()} result${data.totalElements === 1 ? '' : 's'} for "${escapeHtml(data.keyword)}"`;

    // Cards
    resultsList.innerHTML = '';
    for (const doc of data.results) {
        resultsList.appendChild(buildDocumentCard(doc));
    }

    // Pagination
    renderPagination(data.totalPages, data.currentPage);
}

function buildDocumentCard(doc) {
    const card = document.createElement('article');
    card.className  = 'doc-card';
    card.setAttribute('role', 'listitem');

    const ext     = (doc.fileExtension || '').toUpperCase();
    const preview = doc.textPreview
        ? escapeHtml(doc.textPreview)
        : '<em>No text preview available</em>';

    const metaParts = [];
    if (doc.department)   metaParts.push(`<span class="doc-meta-item">🏫 ${escapeHtml(doc.department)}</span>`);
    if (doc.academicYear) metaParts.push(`<span class="doc-meta-item">📅 ${escapeHtml(doc.academicYear)}</span>`);
    if (doc.predictedCategory) metaParts.push(`<span class="doc-meta-item">🏷️ ${escapeHtml(doc.predictedCategory)}</span>`);
    if (doc.fileSizeBytes) metaParts.push(`<span class="doc-meta-item">💾 ${formatBytes(doc.fileSizeBytes)}</span>`);
    if (doc.createdAt)     metaParts.push(`<span class="doc-meta-item">📆 ${formatDate(doc.createdAt)}</span>`);

    card.innerHTML = `
        <div class="doc-card-header">
            <h2 class="doc-title">${escapeHtml(doc.title || doc.originalFilename)}</h2>
            ${ext ? `<span class="doc-type-badge">${ext}</span>` : ''}
        </div>
        ${metaParts.length > 0 ? `<div class="doc-meta">${metaParts.join('')}</div>` : ''}
        <p class="doc-preview">${preview}</p>
        <div class="doc-actions">
            <a
                href="${escapeHtml(getViewUrl(doc.documentUuid))}"
                target="_blank"
                rel="noopener noreferrer"
                class="btn btn-secondary btn-sm"
            >👁️ View</a>
            <a
                href="${escapeHtml(getDownloadUrl(doc.documentUuid))}"
                download
                class="btn btn-primary btn-sm"
            >⬇️ Download</a>
        </div>
    `;

    return card;
}

function renderPagination(total, current) {
    if (total <= 1) {
        pagination.hidden = true;
        return;
    }

    pagination.hidden   = false;
    pagination.innerHTML = '';

    // Previous button
    const prev = makePageButton('‹ Prev', current - 1, current === 0);
    pagination.appendChild(prev);

    // Page number buttons (show up to 7 pages with ellipsis)
    const pages = buildPageRange(current, total);
    for (const p of pages) {
        if (p === '…') {
            const ellipsis = document.createElement('span');
            ellipsis.className = 'page-btn';
            ellipsis.textContent = '…';
            ellipsis.style.cursor = 'default';
            pagination.appendChild(ellipsis);
        } else {
            const btn = makePageButton(String(p + 1), p, false);
            if (p === current) btn.classList.add('active');
            pagination.appendChild(btn);
        }
    }

    // Next button
    const next = makePageButton('Next ›', current + 1, current >= total - 1);
    pagination.appendChild(next);
}

function makePageButton(label, targetPage, disabled) {
    const btn = document.createElement('button');
    btn.className   = 'page-btn';
    btn.textContent = label;
    btn.disabled    = disabled;
    if (!disabled) {
        btn.addEventListener('click', () => {
            currentPage = targetPage;
            runSearch(currentKeyword, currentDepartment, targetPage, currentSize);
            window.scrollTo({ top: 0, behavior: 'smooth' });
        });
    }
    return btn;
}

/** Returns an array of page indices and '…' placeholders. */
function buildPageRange(current, total) {
    if (total <= 7) return Array.from({ length: total }, (_, i) => i);

    const pages = new Set([0, total - 1, current]);
    for (let i = Math.max(0, current - 1); i <= Math.min(total - 1, current + 1); i++) {
        pages.add(i);
    }

    const sorted = Array.from(pages).sort((a, b) => a - b);
    const result = [];
    let prev = -1;
    for (const p of sorted) {
        if (p - prev > 1) result.push('…');
        result.push(p);
        prev = p;
    }
    return result;
}

// ---------------------------------------------------------------------------
// State transitions
// ---------------------------------------------------------------------------

function showLoading() {
    hideAllStates();
    setSearchButtonLoading(true);
    resultsSection.hidden = false;
    stateLoading.hidden   = false;
    resultsList.hidden    = true;
    pagination.hidden     = true;
    resultsSummary.textContent = '';
}

function showEmpty(keyword) {
    hideAllStates();
    resultsSection.hidden = false;
    stateEmpty.hidden     = false;
    emptyMessage.textContent =
        `No documents matched "${keyword}". Try different keywords or remove the department filter.`;
    resultsSummary.textContent = '';
    resultsList.innerHTML      = '';
}

function showError(err) {
    hideAllStates();
    resultsSection.hidden = false;
    stateError.hidden     = false;

    if (err instanceof ApiError) {
        if (err.status === 0) {
            errorMessage.textContent = 'Cannot reach the server. Make sure the backend is running on port 8080.';
        } else if (err.status === 400) {
            // Surface validation errors from the backend in the form
            showFormError(err.fieldErrors.length > 0 ? err.fieldErrors.join(' ') : err.message);
            stateError.hidden = true;
            resultsSection.hidden = true;
        } else {
            errorMessage.textContent = err.message || 'An unexpected error occurred.';
        }
    } else {
        errorMessage.textContent = 'An unexpected error occurred. Please try again.';
    }
}

function hideAllStates() {
    stateLoading.hidden = true;
    stateEmpty.hidden   = true;
    stateError.hidden   = true;
}

// ---------------------------------------------------------------------------
// Helpers
// ---------------------------------------------------------------------------

function setSearchButtonLoading(loading) {
    searchBtn.disabled    = loading;
    btnLabel.hidden       = loading;
    btnSpinner.hidden     = !loading;
}

function showFormError(msg) {
    formError.textContent = msg;
    formError.hidden      = false;
}

function hideFormError() {
    formError.hidden      = true;
    formError.textContent = '';
}

function toggleFilters() {
    const expanded = !filtersPanel.hidden;
    filtersPanel.hidden       = expanded;
    toggleFiltersBtn.textContent = expanded ? '▾ Advanced filters' : '▴ Advanced filters';
}

function formatBytes(bytes) {
    if (bytes < 1024)        return `${bytes} B`;
    if (bytes < 1024 * 1024) return `${(bytes / 1024).toFixed(1)} KB`;
    return `${(bytes / (1024 * 1024)).toFixed(1)} MB`;
}

function formatDate(isoString) {
    if (!isoString) return '';
    try {
        return new Date(isoString).toLocaleDateString(undefined, {
            year: 'numeric', month: 'short', day: 'numeric',
        });
    } catch {
        return '';
    }
}

function escapeHtml(str) {
    if (!str) return '';
    return str
        .replace(/&/g,  '&amp;')
        .replace(/</g,  '&lt;')
        .replace(/>/g,  '&gt;')
        .replace(/"/g,  '&quot;')
        .replace(/'/g,  '&#39;');
}

function updateUrl(keyword, department, page, size) {
    const params = new URLSearchParams({ keyword });
    if (department) params.set('department', department);
    if (page > 0)   params.set('page', page);
    if (size !== 10) params.set('size', size);
    history.replaceState({}, '', `?${params.toString()}`);
}

function restoreFromUrl() {
    const params = new URLSearchParams(window.location.search);
    const keyword = params.get('keyword');
    if (!keyword) return;

    keywordInput.value     = keyword;
    currentKeyword         = keyword;
    if (departmentInput && params.get('department')) {
        departmentInput.value  = params.get('department');
        currentDepartment      = params.get('department');
    }
    currentPage = parseInt(params.get('page') || '0', 10);
    currentSize = parseInt(params.get('size') || '10', 10);
    if (pageSizeSelect) pageSizeSelect.value = String(currentSize);

    runSearch(currentKeyword, currentDepartment, currentPage, currentSize);
}
