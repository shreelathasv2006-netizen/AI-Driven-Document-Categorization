/**
 * AI-Driven Document Categorization System
 * Authentication Module – login.html & register.html
 * Member 1 – User Authentication & Dashboard Module
 */

'use strict';

// ---------------------------------------------------------------------------
// Configuration
// ---------------------------------------------------------------------------
const API_BASE = 'http://localhost:8080/api';

// ---------------------------------------------------------------------------
// Utility helpers
// ---------------------------------------------------------------------------

/**
 * Show or hide a full-width alert box.
 * @param {string} boxId   - element id
 * @param {string} message - text to display
 * @param {'danger'|'success'} type
 */
function showAlert(boxId, message, type = 'danger') {
    const box = document.getElementById(boxId);
    if (!box) return;
    box.textContent = message;
    box.className = `auth-alert alert-${type} show`;
}

function hideAlert(boxId) {
    const box = document.getElementById(boxId);
    if (box) box.className = 'auth-alert';
}

/** Toggle a password input between text and password mode. */
function togglePassword(inputId, btn) {
    const input = document.getElementById(inputId);
    if (!input) return;
    const icon = btn.querySelector('i');
    if (input.type === 'password') {
        input.type = 'text';
        icon.className = 'bi bi-eye-slash';
    } else {
        input.type = 'password';
        icon.className = 'bi bi-eye';
    }
}

/** Mark a form field as invalid with a message. */
function markInvalid(fieldId, errorId, message) {
    const field = document.getElementById(fieldId);
    const error = document.getElementById(errorId);
    if (field) field.classList.add('is-invalid');
    if (error) { error.textContent = message; error.style.display = 'block'; }
}

/** Clear all validation states on a form. */
function clearValidation(formId) {
    const form = document.getElementById(formId);
    if (!form) return;
    form.querySelectorAll('.is-invalid').forEach(el => el.classList.remove('is-invalid'));
    form.querySelectorAll('.invalid-feedback').forEach(el => { el.style.display = 'none'; el.textContent = ''; });
}

/** Set a button to loading/non-loading state. */
function setLoading(btnId, spinnerId, textId, loading) {
    const btn = document.getElementById(btnId);
    const spinner = document.getElementById(spinnerId);
    const text = document.getElementById(textId);
    if (!btn) return;
    btn.disabled = loading;
    if (spinner) spinner.classList.toggle('d-none', !loading);
    if (text && loading) text.textContent = 'Please wait…';
}

// ---------------------------------------------------------------------------
// Email format validation
// ---------------------------------------------------------------------------
function isValidEmail(email) {
    return /^[^\s@]+@[^\s@]+\.[^\s@]+$/.test(email);
}

// ---------------------------------------------------------------------------
// Password strength checker
// ---------------------------------------------------------------------------
function checkPasswordStrength(password) {
    let score = 0;
    if (password.length >= 8)  score++;
    if (password.length >= 12) score++;
    if (/[A-Z]/.test(password)) score++;
    if (/[a-z]/.test(password)) score++;
    if (/\d/.test(password))    score++;
    if (/[^A-Za-z0-9]/.test(password)) score++;

    const levels = [
        { label: '',           color: '',          pct: 0   },
        { label: 'Very weak',  color: '#ea4335',   pct: 20  },
        { label: 'Weak',       color: '#ff7043',   pct: 35  },
        { label: 'Fair',       color: '#fbbc04',   pct: 55  },
        { label: 'Good',       color: '#34a853',   pct: 75  },
        { label: 'Strong',     color: '#1e8449',   pct: 90  },
        { label: 'Very strong',color: '#1e8449',   pct: 100 },
    ];
    return levels[Math.min(score, 6)];
}

// ---------------------------------------------------------------------------
// LOGIN FORM
// ---------------------------------------------------------------------------
(function initLoginForm() {
    const form = document.getElementById('loginForm');
    if (!form) return; // Not on login page

    form.addEventListener('submit', async function (e) {
        e.preventDefault();
        clearValidation('loginForm');
        hideAlert('alertBox');

        const identifier = document.getElementById('identifier').value.trim();
        const password   = document.getElementById('password').value;

        // --- Client-side validation ---
        let valid = true;

        if (!identifier) {
            markInvalid('identifier', 'identifierError', 'Email or username is required.');
            valid = false;
        }

        if (!password) {
            markInvalid('password', 'passwordError', 'Password is required.');
            valid = false;
        }

        if (!valid) return;

        // --- API call ---
        setLoading('loginBtn', 'loginSpinner', 'loginBtnText', true);

        try {
            const res = await fetch(`${API_BASE}/auth/login`, {
                method: 'POST',
                headers: { 'Content-Type': 'application/json' },
                credentials: 'include', // include session cookie
                body: JSON.stringify({ identifier, password })
            });

            const data = await res.json();

            if (res.ok && data.success) {
                // Store minimal user info for the dashboard
                sessionStorage.setItem('user', JSON.stringify(data.data));
                showAlert('alertBox', 'Login successful! Redirecting…', 'success');
                setTimeout(() => { window.location.replace('dashboard.html'); }, 800);
            } else {
                showAlert('alertBox', data.message || 'Invalid email/username or password.');
                setLoading('loginBtn', 'loginSpinner', 'loginBtnText', false);
                document.getElementById('loginBtnText').textContent = 'Sign In';
            }

        } catch (err) {
            showAlert('alertBox', 'Could not connect to the server. Please ensure the backend is running.');
            setLoading('loginBtn', 'loginSpinner', 'loginBtnText', false);
            document.getElementById('loginBtnText').textContent = 'Sign In';
        }
    });
})();

// ---------------------------------------------------------------------------
// REGISTER FORM
// ---------------------------------------------------------------------------
(function initRegisterForm() {
    const form = document.getElementById('registerForm');
    if (!form) return; // Not on register page

    // Live password strength indicator
    const passwordInput = document.getElementById('password');
    if (passwordInput) {
        passwordInput.addEventListener('input', function () {
            const bar   = document.getElementById('strengthBar');
            const label = document.getElementById('strengthLabel');
            if (!bar || !label) return;
            const strength = checkPasswordStrength(this.value);
            bar.style.width           = strength.pct + '%';
            bar.style.backgroundColor = strength.color;
            label.textContent         = strength.label ? `Strength: ${strength.label}` : '';
        });
    }

    form.addEventListener('submit', async function (e) {
        e.preventDefault();
        clearValidation('registerForm');
        hideAlert('alertBox');

        const fullName        = document.getElementById('fullName').value.trim();
        const username        = document.getElementById('username').value.trim();
        const email           = document.getElementById('email').value.trim();
        const password        = document.getElementById('password').value;
        const confirmPassword = document.getElementById('confirmPassword').value;

        // --- Client-side validation ---
        let valid = true;

        if (!fullName || fullName.length < 2) {
            markInvalid('fullName', 'fullNameError', 'Full name must be at least 2 characters.');
            valid = false;
        }

        if (!username || username.length < 3) {
            markInvalid('username', 'usernameError', 'Username must be at least 3 characters.');
            valid = false;
        } else if (!/^[a-zA-Z0-9_]+$/.test(username)) {
            markInvalid('username', 'usernameError', 'Username may only contain letters, digits, and underscores.');
            valid = false;
        }

        if (!email) {
            markInvalid('email', 'emailError', 'Email address is required.');
            valid = false;
        } else if (!isValidEmail(email)) {
            markInvalid('email', 'emailError', 'Please enter a valid email address.');
            valid = false;
        }

        if (!password || password.length < 8) {
            markInvalid('password', 'passwordError', 'Password must be at least 8 characters.');
            valid = false;
        } else if (!/(?=.*[A-Z])(?=.*[a-z])(?=.*\d)/.test(password)) {
            markInvalid('password', 'passwordError',
                'Password must include at least one uppercase letter, one lowercase letter, and one digit.');
            valid = false;
        }

        if (!confirmPassword) {
            markInvalid('confirmPassword', 'confirmPasswordError', 'Please confirm your password.');
            valid = false;
        } else if (password !== confirmPassword) {
            markInvalid('confirmPassword', 'confirmPasswordError', 'Passwords do not match.');
            valid = false;
        }

        if (!valid) return;

        // --- API call ---
        setLoading('registerBtn', 'registerSpinner', 'registerBtnText', true);

        try {
            const res = await fetch(`${API_BASE}/auth/register`, {
                method: 'POST',
                headers: { 'Content-Type': 'application/json' },
                body: JSON.stringify({ fullName, username, email, password, confirmPassword })
            });

            const data = await res.json();

            if (res.status === 201 && data.success) {
                showAlert('alertBox',
                    'Account created successfully! Redirecting to login…', 'success');
                setTimeout(() => { window.location.href = 'login.html'; }, 1500);
            } else {
                showAlert('alertBox', data.message || 'Registration failed. Please try again.');
                setLoading('registerBtn', 'registerSpinner', 'registerBtnText', false);
                document.getElementById('registerBtnText').textContent = 'Create Account';
            }

        } catch (err) {
            showAlert('alertBox', 'Could not connect to the server. Please ensure the backend is running.');
            setLoading('registerBtn', 'registerSpinner', 'registerBtnText', false);
            document.getElementById('registerBtnText').textContent = 'Create Account';
        }
    });
})();

// ---------------------------------------------------------------------------
// Forgot password modal (UI-only; password reset backend not in scope for V1)
// ---------------------------------------------------------------------------
(function initForgotPassword() {
    const btn = document.getElementById('forgotSubmitBtn');
    if (!btn) return;

    btn.addEventListener('click', function () {
        const email = document.getElementById('forgotEmail').value.trim();
        if (!email || !isValidEmail(email)) {
            showAlert('forgotAlertBox', 'Please enter a valid email address.');
            return;
        }
        // Show informational message – full reset flow is a future feature
        showAlert('forgotAlertBox',
            'Password reset is not yet implemented in this version. Please contact your administrator.',
            'success');
    });
})();
