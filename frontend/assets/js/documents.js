/**
 * Document Upload & Storage module (Member 2).
 *
 * Handles: drag-and-drop / browse file selection, client-side validation
 * feedback, uploads with progress via XMLHttpRequest, success and error
 * notifications, and the uploaded documents table (download / delete).
 */
'use strict';

const API = {
    base: 'http://localhost:8080/api/documents',
    upload: () => `${API.base}/upload`,
    list: () => `${API.base}`,
    single: (id) => `${API.base}/${id}`,
    download: (id) => `${API.base}/${id}/download`,
};

const MAX_FILE_SIZE = 10 * 1024 * 1024; // 10 MB
const ALLOWED_EXTENSIONS = ['pdf', 'docx', 'jpg', 'jpeg', 'png'];

/** @type {Map<string, File>} keyed by file name + size signature */
const selectedFiles = new Map();

// ---------------------------------------------------------------------------
// DOM helpers
// ---------------------------------------------------------------------------
const $ = (id) => document.getElementById(id);

function formatSize(bytes) {
    if (bytes === 0) return '0 B';
    const units = ['B', 'KB', 'MB', 'GB'];
    const i = Math.min(Math.floor(Math.log(bytes) / Math.log(1024)), units.length - 1);
    return `${(bytes / Math.pow(1024, i)).toFixed(i === 0 ? 0 : 1)} ${units[i]}`;
}

function extensionOf(name) {
    const dot = name.lastIndexOf('.');
    return dot < 0 ? '' : name.slice(dot + 1).toLowerCase();
}

// ---------------------------------------------------------------------------
// Notifications
// ---------------------------------------------------------------------------
function notify(message, type = 'info', timeout = 5000) {
    const area = $('notification-area');
    const el = document.createElement('div');
    el.className = `notification notification--${type}`;
    el.textContent = message;
    area.appendChild(el);
    setTimeout(() => el.remove(), timeout);
}

// ---------------------------------------------------------------------------
// Selection & validation feedback
// ---------------------------------------------------------------------------
function fileKey(file) {
    return `${file.name}:${file.size}:${file.lastModified}`;
}

function validateLocally(file) {
    const ext = extensionOf(file.name);
    if (!ALLOWED_EXTENSIONS.includes(ext)) {
        return `Unsupported file type ".${ext || 'unknown'}". Allowed: PDF, DOCX, JPG, JPEG, PNG.`;
    }
    if (file.size === 0) {
        return 'The file is empty.';
    }
    if (file.size > MAX_FILE_SIZE) {
        return `File is ${formatSize(file.size)}; the maximum is 10 MB.`;
    }
    return null;
}

function addFiles(fileList) {
    let added = 0;
    for (const file of fileList) {
        const error = validateLocally(file);
        if (error) {
            notify(`"${file.name}" was not added: ${error}`, 'error');
            continue;
        }
        selectedFiles.set(fileKey(file), file);
        added++;
    }
    if (added > 0) notify(`${added} file(s) added to the selection.`, 'info', 2500);
    renderSelectedFiles();
}

function removeSelected(key) {
    selectedFiles.delete(key);
    renderSelectedFiles();
}

function renderSelectedFiles() {
    const section = $('selected-files');
    const list = $('file-list');
    const uploadBtn = $('upload-btn');
    list.innerHTML = '';

    for (const [key, file] of selectedFiles) {
        const li = document.createElement('li');
        li.className = 'file-item';
        li.dataset.key = key;

        const info = document.createElement('div');
        const name = document.createElement('div');
        name.className = 'file-item__name';
        name.textContent = file.name;
        const meta = document.createElement('div');
        meta.className = 'file-item__meta';
        meta.textContent = `${extensionOf(file.name).toUpperCase()} · ${formatSize(file.size)} · ${file.type || 'unknown type'}`;
        info.append(name, meta);

        const status = document.createElement('span');
        status.className = 'file-item__status';
        status.dataset.role = 'status';
        status.textContent = 'Ready';

        const remove = document.createElement('button');
        remove.type = 'button';
        remove.className = 'file-item__remove';
        remove.setAttribute('aria-label', `Remove ${file.name}`);
        remove.textContent = '✕';
        remove.addEventListener('click', () => removeSelected(key));

        li.append(info, status, remove);
        list.appendChild(li);
    }

    section.hidden = selectedFiles.size === 0;
    uploadBtn.disabled = selectedFiles.size === 0;
}

function setItemStatus(key, text, cls) {
    const li = document.querySelector(`.file-item[data-key="${CSS.escape(key)}"]`);
    if (!li) return;
    const status = li.querySelector('[data-role="status"]');
    status.textContent = text;
    status.className = `file-item__status ${cls || ''}`;
}

function setItemProgress(key, percent) {
    let li = document.querySelector(`.file-item[data-key="${CSS.escape(key)}"]`);
    if (!li) return;
    let progress = li.querySelector('.progress');
    if (!progress) {
        progress = document.createElement('div');
        progress.className = 'progress';
        progress.innerHTML = '<div class="progress__bar"></div>';
        li.appendChild(progress);
    }
    progress.querySelector('.progress__bar').style.width = `${percent}%`;
}

// ---------------------------------------------------------------------------
// Upload (single request, all files, per-file progress)
// ---------------------------------------------------------------------------
function uploadSelected() {
    if (selectedFiles.size === 0) return;
    const files = [...selectedFiles.values()];
    const uploadBtn = $('upload-btn');
    uploadBtn.disabled = true;
    uploadBtn.textContent = 'Uploading…';

    for (const file of files) setItemStatus(fileKey(file), 'Uploading…', '');

    const form = new FormData();
    if (files.length === 1) {
        form.append('file', files[0], files[0].name);
    } else {
        for (const file of files) form.append('files', file, file.name);
    }

    const xhr = new XMLHttpRequest();
    xhr.open('POST', files.length === 1 ? API.upload() : `${API.base}/upload-multiple`);
    xhr.responseType = 'json';

    xhr.upload.addEventListener('progress', (e) => {
        if (!e.lengthComputable) return;
        const percent = Math.round((e.loaded / e.total) * 100);
        for (const file of files) setItemProgress(fileKey(file), percent);
        if (percent >= 100) {
            for (const file of files) setItemStatus(fileKey(file), 'Processing…', '');
        }
    });

    xhr.addEventListener('load', () => {
        const body = xhr.response || {};
        if (xhr.status >= 200 && xhr.status < 300) {
            const saved = body.document ? [body.document] : (body.documents || []);
            for (const file of files) {
                setItemStatus(fileKey(file), 'Uploaded ✓', 'is-ok');
            }
            notify(`${saved.length} document(s) uploaded successfully.`, 'success');
            for (const file of files) setTimeout(() => removeSelected(fileKey(file)), 600);
            refreshDocumentTable();
        } else {
            const message = body.message || `Upload failed (HTTP ${xhr.status}).`;
            for (const file of files) setItemStatus(fileKey(file), 'Failed ✗', 'is-error');
            const failed = body.failed || [];
            for (const f of failed) notify(`"${f.filename}": ${f.reason}`, 'error', 8000);
            if (failed.length === 0) notify(message, 'error', 8000);
        }
        uploadBtn.disabled = false;
        uploadBtn.textContent = 'Upload Documents';
    });

    xhr.addEventListener('error', () => {
        for (const file of files) setItemStatus(fileKey(file), 'Failed ✗', 'is-error');
        notify('Network error: could not reach the server. Is the backend running on port 8080?', 'error', 8000);
        uploadBtn.disabled = false;
        uploadBtn.textContent = 'Upload Documents';
    });

    xhr.send(form);
}

// ---------------------------------------------------------------------------
// Uploaded documents table
// ---------------------------------------------------------------------------
async function refreshDocumentTable() {
    const tbody = $('doc-table-body');
    tbody.innerHTML = '<tr><td colspan="6" class="doc-table__empty">Loading…</td></tr>';

    let documents;
    try {
        const response = await fetch(API.list());
        if (!response.ok) throw new Error(`HTTP ${response.status}`);
        documents = await response.json();
    } catch (err) {
        tbody.innerHTML = `<tr><td colspan="6" class="doc-table__empty">Could not load documents (${err.message}). Is the backend running?</td></tr>`;
        return;
    }

    if (!Array.isArray(documents) || documents.length === 0) {
        tbody.innerHTML = '<tr><td colspan="6" class="doc-table__empty">No documents uploaded yet.</td></tr>';
        return;
    }

    tbody.innerHTML = '';
    for (const doc of documents) {
        const tr = document.createElement('tr');

        tr.innerHTML = `
            <td>${doc.id}</td>
            <td class="doc-name">${escapeHtml(doc.originalFilename)}</td>
            <td><span class="file-type-badge">${escapeHtml(doc.fileExtension)}</span></td>
            <td>${formatSize(doc.fileSize)}</td>
            <td>${formatDate(doc.uploadDate)}</td>
            <td>
                <span class="doc-actions">
                    <button class="btn btn--link" data-action="view" data-id="${doc.id}">Details</button>
                    <a class="btn btn--link" href="${API.download(doc.id)}">Download</a>
                    <button class="btn btn--danger btn--small" data-action="delete" data-id="${doc.id}">Delete</button>
                </span>
            </td>`;

        tr.querySelector('[data-action="view"]').addEventListener('click', () => showDocumentDetails(doc.id));
        tr.querySelector('[data-action="delete"]').addEventListener('click', () => deleteDocument(doc.id, doc.originalFilename));
        tbody.appendChild(tr);
    }
}

async function deleteDocument(id, filename) {
    if (!confirm(`Delete "${filename}"? This removes the file from the server.`)) return;
    try {
        const response = await fetch(API.single(id), { method: 'DELETE' });
        if (!response.ok) {
            const body = await response.json().catch(() => ({}));
            throw new Error(body.message || `HTTP ${response.status}`);
        }
        notify(`"${filename}" deleted.`, 'success');
        refreshDocumentTable();
    } catch (err) {
        notify(`Delete failed: ${err.message}`, 'error', 8000);
    }
}

// ---------------------------------------------------------------------------
// Utilities
// ---------------------------------------------------------------------------
function escapeHtml(value) {
    const div = document.createElement('div');
    div.textContent = String(value ?? '');
    return div.innerHTML;
}

function formatDate(iso) {
    if (!iso) return '—';
    const date = new Date(iso);
    if (Number.isNaN(date.getTime())) return iso;
    return date.toLocaleString();
}

// ---------------------------------------------------------------------------
// Document details by ID
// ---------------------------------------------------------------------------
async function showDocumentDetails(id) {
    const panel = $('doc-details');
    try {
        const response = await fetch(API.single(id));
        if (!response.ok) {
            const body = await response.json().catch(() => ({}));
            throw new Error(body.message || `HTTP ${response.status}`);
        }
        const doc = await response.json();

        $('doc-details-id').textContent = `#${doc.id}`;
        $('doc-details-name').textContent = doc.originalFilename;
        $('doc-details-type').textContent = doc.fileType;
        $('doc-details-ext').textContent = doc.fileExtension;
        $('doc-details-size').textContent = formatSize(doc.fileSize);
        $('doc-details-date').textContent = formatDate(doc.uploadDate);
        $('doc-details-download').href = API.download(doc.id);

        const deleteBtn = $('doc-details-delete');
        deleteBtn.replaceWith(deleteBtn.cloneNode(true)); // drop old listeners
        $('doc-details-delete').addEventListener('click', () => {
            deleteDocument(doc.id, doc.originalFilename).then(() => hideDocumentDetails());
        });

        panel.hidden = false;
        panel.scrollIntoView({ behavior: 'smooth', block: 'nearest' });
    } catch (err) {
        notify(`Could not load document ${id}: ${err.message}`, 'error', 8000);
        panel.hidden = true;
    }
}

function hideDocumentDetails() {
    $('doc-details').hidden = true;
}

// ---------------------------------------------------------------------------
// Event wiring
// ---------------------------------------------------------------------------
function init() {
    const dropZone = $('drop-zone');
    const fileInput = $('file-input');
    const browseBtn = $('browse-btn');

    browseBtn.addEventListener('click', (e) => {
        e.stopPropagation();
        fileInput.click();
    });
    dropZone.addEventListener('click', () => fileInput.click());
    dropZone.addEventListener('keydown', (e) => {
        if (e.key === 'Enter' || e.key === ' ') fileInput.click();
    });

    ['dragenter', 'dragover'].forEach((type) =>
        dropZone.addEventListener(type, (e) => {
            e.preventDefault();
            dropZone.classList.add('is-dragover');
        }));
    ['dragleave', 'drop'].forEach((type) =>
        dropZone.addEventListener(type, (e) => {
            e.preventDefault();
            dropZone.classList.remove('is-dragover');
        }));
    dropZone.addEventListener('drop', (e) => {
        if (e.dataTransfer?.files?.length) addFiles(e.dataTransfer.files);
    });

    fileInput.addEventListener('change', () => {
        addFiles(fileInput.files);
        fileInput.value = ''; // allow re-selecting the same file
    });

    $('upload-btn').addEventListener('click', uploadSelected);
    $('clear-btn').addEventListener('click', () => {
        selectedFiles.clear();
        renderSelectedFiles();
    });
    $('refresh-btn').addEventListener('click', refreshDocumentTable);

    $('find-form').addEventListener('submit', (e) => {
        e.preventDefault();
        const id = $('find-id').value.trim();
        if (!id || Number(id) < 1) {
            notify('Enter a valid document ID (a positive number).', 'warning');
            return;
        }
        showDocumentDetails(id);
    });
    $('doc-details-close').addEventListener('click', hideDocumentDetails);

    refreshDocumentTable();
}

document.addEventListener('DOMContentLoaded', init);
