/**
 * AI-Driven Document Categorization System
 * Dashboard JavaScript Module
 * Member 1 – User Authentication & Dashboard Module
 */

'use strict';

// ---------------------------------------------------------------------------
// Configuration
// ---------------------------------------------------------------------------
const API_BASE = 'http://localhost:8080/api';

// ---------------------------------------------------------------------------
// Bootstrap on DOM ready
// ---------------------------------------------------------------------------
document.addEventListener('DOMContentLoaded', async function () {
    await verifySession();
    loadUserInfo();
});

// ---------------------------------------------------------------------------
// Session guard
// ---------------------------------------------------------------------------
/**
 * Calls GET /api/auth/me to verify the server-side session is still valid.
 *
 * Rules:
 * - 200 OK  → authenticated; refresh sessionStorage and stay on dashboard.
 * - 401/403 → definitely not authenticated; redirect to login.
 * - Network error / 5xx → backend may be temporarily unavailable;
 *   fall back to sessionStorage so the user isn't kicked out by a hiccup.
 *   If sessionStorage is also empty, redirect.
 */
async function verifySession() {
    try {
        const res = await fetch(`${API_BASE}/auth/me`, {
            method: 'GET',
            credentials: 'include',   // send JSESSIONID cookie
            cache: 'no-store'         // never serve from browser cache
        });

        if (res.status === 401 || res.status === 403) {
            // Server says: not authenticated – go to login
            redirectToLogin();
            return;
        }

        if (res.ok) {
            const data = await res.json();
            if (data.success && data.data) {
                // Session is valid – refresh local copy of user data
                sessionStorage.setItem('user', JSON.stringify(data.data));
            } else {
                // Unexpected payload structure
                redirectToLogin();
            }
            return;
        }

        // Any other status (5xx, etc.) – don't redirect; use cached data
        const cached = sessionStorage.getItem('user');
        if (!cached) {
            redirectToLogin();
        } else {
            console.warn('[Dashboard] /api/auth/me returned', res.status, '– using cached user data');
        }

    } catch (err) {
        // Network error – backend unreachable (e.g. server not started)
        const cached = sessionStorage.getItem('user');
        if (!cached) {
            redirectToLogin();
        } else {
            console.warn('[Dashboard] Backend unreachable – using cached user data. Error:', err.message);
        }
    }
}

function redirectToLogin() {
    sessionStorage.removeItem('user');
    window.location.replace('login.html');
}

// ---------------------------------------------------------------------------
// Populate UI with user info
// ---------------------------------------------------------------------------
function loadUserInfo() {
    const raw = sessionStorage.getItem('user');
    if (!raw) return;

    let user;
    try { user = JSON.parse(raw); } catch { return; }

    const initials = getInitials(user.fullName || user.username || '?');

    // Sidebar
    safeText('sidebarUserName', user.fullName || user.username);
    safeText('sidebarUserRole', user.role || 'USER');
    safeText('sidebarAvatar', initials);

    // Header
    safeText('headerUserName', user.fullName || user.username);
    safeText('headerAvatar', initials);
    safeText('dropdownFullName', user.fullName || user.username);
    safeText('dropdownEmail', user.email || '—');

    // Welcome banner
    const firstName = (user.fullName || user.username || 'User').split(' ')[0];
    safeText('welcomeHeading', `Welcome back, ${firstName}! 👋`);

    // Profile section
    safeText('profileAvatar', initials);
    safeText('profileFullName', user.fullName || '—');
    safeText('profileRole', user.role || 'USER');
    safeText('profileDetailFullName', user.fullName || '—');
    safeText('profileDetailUsername', user.username || '—');
    safeText('profileDetailEmail', user.email || '—');
    safeText('profileDetailProvider', user.authProvider || '—');
    safeText('profileDetailRole', user.role || '—');
    safeText('profileDetailCreated', formatDate(user.createdAt));

    // Stats placeholders – to be populated by other team members' modules
    safeText('statTotal', '0');
    safeText('statProcessed', '0');
    safeText('statPending', '0');
    safeText('statCategories', '0');
}

// ---------------------------------------------------------------------------
// Navigation helpers
// ---------------------------------------------------------------------------

function showDashboard() {
    document.getElementById('pageTitle').textContent = 'Dashboard';
    showSection('sectionDashboard');
    setActiveNav(null);
    document.querySelectorAll('.sidebar-nav-item')[0].classList.add('active');
}

function showProfileSection() {
    document.getElementById('pageTitle').textContent = 'My Profile';
    showSection('sectionProfile');
    setActiveNav('sidebarProfile');
}

function showPlaceholder(featureName) {
    document.getElementById('pageTitle').textContent = featureName;
    document.getElementById('placeholderTitle').textContent = featureName + ' – Coming Soon';
    document.getElementById('placeholderDesc').textContent =
        `The "${featureName}" feature is being developed by another team member and will be integrated soon.`;
    showSection('sectionPlaceholder');
    setActiveNav(null);
}

function showSection(sectionId) {
    ['sectionDashboard', 'sectionProfile', 'sectionPlaceholder'].forEach(id => {
        const el = document.getElementById(id);
        if (el) el.classList.add('d-none');
    });
    const target = document.getElementById(sectionId);
    if (target) target.classList.remove('d-none');
}

function setActiveNav(activeId) {
    document.querySelectorAll('.sidebar-nav-item').forEach(el => el.classList.remove('active'));
    if (activeId) {
        const el = document.getElementById(activeId);
        if (el) el.classList.add('active');
    }
}

// ---------------------------------------------------------------------------
// Logout
// ---------------------------------------------------------------------------
async function logout() {
    try {
        await fetch(`${API_BASE}/auth/logout`, {
            method: 'POST',
            credentials: 'include'
        });
    } catch (_) {
        // Server-side logout failed – still clear client state
    }
    sessionStorage.removeItem('user');
    window.location.replace('login.html?logout=true');
}

// ---------------------------------------------------------------------------
// Sidebar toggle (mobile)
// ---------------------------------------------------------------------------
function toggleSidebar() {
    document.getElementById('sidebar').classList.toggle('open');
    document.getElementById('sidebarOverlay').classList.toggle('show');
}

function closeSidebar() {
    document.getElementById('sidebar').classList.remove('open');
    document.getElementById('sidebarOverlay').classList.remove('show');
}

window.addEventListener('resize', function () {
    if (window.innerWidth > 768) closeSidebar();
});

// ---------------------------------------------------------------------------
// Utility functions
// ---------------------------------------------------------------------------

function getInitials(name) {
    return name.split(' ')
        .filter(Boolean)
        .slice(0, 2)
        .map(w => w[0].toUpperCase())
        .join('');
}

function safeText(elementId, text) {
    const el = document.getElementById(elementId);
    if (el) el.textContent = text;
}

function formatDate(dateStr) {
    if (!dateStr) return '—';
    try {
        return new Date(dateStr).toLocaleDateString('en-US', {
            year: 'numeric', month: 'long', day: 'numeric'
        });
    } catch {
        return dateStr;
    }
}
