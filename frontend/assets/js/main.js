/**
 * AI-Driven Document Categorization and Retrieval System
 * Main JavaScript Entry Point – Placeholder
 *
 * Status: Not yet implemented.
 *
 * This file will serve as the application entry point and will be
 * responsible for:
 *   - Initialising the single-page application shell
 *   - Loading page components dynamically
 *   - Bootstrapping client-side routing
 *   - Registering global event listeners
 *   - Communicating with the Spring Boot REST API
 */

'use strict';

// ---------------------------------------------------------------------------
// Configuration (values will be injected from a build step or env template)
// ---------------------------------------------------------------------------
const APP_CONFIG = {
  apiBaseUrl: 'http://localhost:8080/api/v1',
  aiServiceUrl: 'http://localhost:8000',
  appName: 'DocCategorize',
};

// ---------------------------------------------------------------------------
// Application bootstrap (placeholder)
// ---------------------------------------------------------------------------
document.addEventListener('DOMContentLoaded', () => {
  console.info(`[${APP_CONFIG.appName}] Application shell loaded.`);
  // Redirect from the index shell to the login page
  if (window.location.pathname === '/' || window.location.pathname.endsWith('index.html')) {
    window.location.replace('login.html');
  }
});
