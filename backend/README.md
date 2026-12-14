# Member 1 – User Authentication & Dashboard Module

## Overview

This module implements the complete User Authentication and Dashboard for the AI-Driven Document Categorization system.

**Technologies:** Java 21, Spring Boot 3.3.4, Spring Security, Spring Data JPA, Spring OAuth2 Client, MySQL 8, BCrypt

---

## Project Requirements

| Tool | Version |
|------|---------|
| JDK | 21 (Eclipse Temurin recommended) |
| Maven | 3.9.x (via included wrapper `mvnw.cmd`) |
| MySQL | 8.0+ |
| Browser | Any modern browser |

---

## MySQL Database Setup

### 1. Create the database

Open MySQL CLI and run:

```sql
CREATE DATABASE IF NOT EXISTS ai_document_categorization
    CHARACTER SET utf8mb4
    COLLATE utf8mb4_unicode_ci;
```

The `users` table is created automatically by Hibernate (`ddl-auto=update`) on first startup.

### 2. Manual schema (optional)

The SQL scripts in `../database/schema/` can also be run:

```bash
mysql -u root -p ai_document_categorization < ../database/schema/02_create_users_table.sql
```

---

## Environment Variable Configuration

For production / CI, set these environment variables:

| Variable | Description | Default |
|----------|-------------|---------|
| `DB_HOST` | MySQL hostname | `localhost` |
| `DB_PORT` | MySQL port | `3306` |
| `DB_NAME` | Database name | `ai_document_categorization` |
| `DB_USERNAME` | MySQL username | `root` |
| `DB_PASSWORD` | MySQL password | _(empty)_ |
| `GOOGLE_CLIENT_ID` | Google OAuth2 Client ID | `disabled` |
| `GOOGLE_CLIENT_SECRET` | Google OAuth2 Client Secret | `disabled` |
| `SERVER_PORT` | Spring Boot port | `8080` |

For **local development**, edit `src/main/resources/application-local.properties` directly
(this file is in `.gitignore`):

```properties
spring.datasource.password=YourMySQLPasswordHere
```

---

## Google OAuth2 Setup Instructions

1. Go to [Google Cloud Console](https://console.cloud.google.com/).
2. Create a new project (or use an existing one).
3. Navigate to **APIs & Services → Credentials**.
4. Click **Create Credentials → OAuth 2.0 Client ID**.
5. Set Application Type to **Web application**.
6. Add Authorized Redirect URI:
   ```
   http://localhost:8080/login/oauth2/code/google
   ```
7. Copy the **Client ID** and **Client Secret**.
8. In `application-local.properties`, set:
   ```properties
   spring.security.oauth2.client.registration.google.client-id=YOUR_CLIENT_ID
   spring.security.oauth2.client.registration.google.client-secret=YOUR_CLIENT_SECRET
   ```

---

## How to Run the Spring Boot Backend

### Option A — Maven Wrapper (recommended, no Maven install needed)

```cmd
cd backend

REM Edit application-local.properties with your MySQL password first

mvnw.cmd spring-boot:run -Dspring-boot.run.profiles=local
```

### Option B — Run the built JAR

```cmd
cd backend
mvnw.cmd package -DskipTests

java -jar target/doc-categorization-0.0.1-SNAPSHOT.jar ^
     --spring.profiles.active=local ^
     --spring.datasource.password=YourPassword
```

The API will be available at: **http://localhost:8080**

---

## How to Run the Frontend

### Option A — Served by Spring Boot (simplest)

The Spring Boot app automatically serves the `../frontend/` folder at `http://localhost:8080`.
Just open `http://localhost:8080/login.html` in your browser.

### Option B — VS Code Live Server

1. Install the **Live Server** extension in VS Code.
2. Right-click `frontend/login.html` → **Open with Live Server**.
3. The frontend runs on `http://127.0.0.1:5500`.
4. The CORS configuration already allows this origin.

### Option C — Python simple server

```bash
python -m http.server 3000 --directory frontend
```

Then open `http://localhost:3000/login.html`.

---

## API Endpoint Documentation

Base URL: `http://localhost:8080/api/auth`

| Method | Endpoint | Auth Required | Description |
|--------|----------|---------------|-------------|
| `POST` | `/api/auth/register` | No | Register a new user |
| `POST` | `/api/auth/login` | No | Login with email/username + password |
| `GET` | `/api/auth/me` | Yes | Get current user profile |
| `POST` | `/api/auth/logout` | Yes | Invalidate session and logout |

### POST /api/auth/register

**Request body:**
```json
{
  "fullName": "John Doe",
  "username": "johndoe",
  "email": "john@example.com",
  "password": "Secret123",
  "confirmPassword": "Secret123"
}
```

**Success (201):**
```json
{
  "success": true,
  "message": "Registration successful. Please log in.",
  "data": {
    "id": 1,
    "fullName": "John Doe",
    "username": "johndoe",
    "email": "john@example.com",
    "role": "USER",
    "authProvider": "LOCAL",
    "createdAt": "2026-12-12T07:00:00"
  }
}
```

**Errors (400):**
- `"Email address is already registered"`
- `"Username is already taken"`
- `"Passwords do not match"`

---

### POST /api/auth/login

**Request body:**
```json
{
  "identifier": "john@example.com",
  "password": "Secret123"
}
```

The `identifier` field accepts either an email address or a username.

**Success (200):** Returns the same `UserResponse` as registration and sets a `JSESSIONID` session cookie.

**Error (401):** `"Invalid email/username or password"`

---

### GET /api/auth/me

Requires the `JSESSIONID` cookie set by `/login`. Returns the current user profile.

---

### POST /api/auth/logout

Invalidates the HTTP session. Redirects the client to `login.html?logout=true`.

---

## Password Policy

- Minimum 8 characters
- At least one uppercase letter (A–Z)
- At least one lowercase letter (a–z)
- At least one digit (0–9)
- Stored as a BCrypt hash (strength 10) — never plain text

---

## Security Notes

- Passwords are hashed with BCrypt before storage.
- Session-based authentication (JSESSIONID cookie, `SameSite`, `HttpOnly`).
- CSRF is disabled — the frontend uses JSON REST API calls, not HTML form submissions.
- Unauthenticated requests to protected endpoints return HTTP 401 (not a redirect).
- Google OAuth user accounts are stored in the same `users` table with `auth_provider=GOOGLE`.
- The dashboard verifies the session on every load via `GET /api/auth/me`.

---

## Project Structure (Member 1 files)

```
backend/src/main/java/com/college/doccategorization/
├── DocCategorizationApplication.java       # Spring Boot entry point
├── config/
│   ├── SecurityConfig.java                 # Spring Security + OAuth2
│   └── WebMvcConfig.java                   # Static frontend serving
├── controller/
│   └── AuthController.java                 # REST endpoints
├── dto/
│   ├── ApiResponse.java                    # Generic API wrapper
│   ├── LoginRequest.java                   # Login payload
│   ├── RegisterRequest.java                # Registration payload
│   └── UserResponse.java                   # Safe user response DTO
├── entity/
│   └── User.java                           # JPA User entity
├── exception/
│   ├── BadRequestException.java
│   ├── ResourceNotFoundException.java
│   └── GlobalExceptionHandler.java         # Centralised error handling
├── repository/
│   └── UserRepository.java                 # Spring Data JPA methods
├── security/
│   ├── CustomUserDetailsService.java       # UserDetailsService impl
│   ├── OAuth2LoginSuccessHandler.java      # Google OAuth success
│   └── OAuth2LoginFailureHandler.java      # Google OAuth failure
└── service/
    └── AuthService.java                    # Business logic

backend/src/main/resources/
├── application.properties                  # Main config (env-var based)
└── application-local.properties            # Local overrides (gitignored)

frontend/
├── login.html                              # Login page
├── register.html                           # Registration page
├── dashboard.html                          # Main dashboard
└── assets/
    ├── css/
    │   ├── auth.css                        # Login/register styles
    │   └── dashboard.css                   # Dashboard styles
    └── js/
        ├── auth.js                         # Login + register logic
        └── dashboard.js                    # Dashboard + session guard

database/schema/
├── 01_create_database.sql
└── 02_create_users_table.sql
```

---

## Troubleshooting

| Problem | Solution |
|---------|----------|
| `Access denied for user 'root'` | Set `spring.datasource.password` in `application-local.properties` |
| `Communications link failure` | Make sure MySQL is running (`net start MySQL80`) |
| Google login returns error | Check that `GOOGLE_CLIENT_ID` / `GOOGLE_CLIENT_SECRET` are configured |
| Dashboard redirects to login immediately | Backend is not running or session expired — start the backend first |
| CORS error in browser console | Ensure the frontend origin is in `SecurityConfig.corsConfigurationSource()` |
| `Port 8080 already in use` | Change `server.port` in `application-local.properties` |
