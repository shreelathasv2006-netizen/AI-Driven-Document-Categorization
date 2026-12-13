# Backend – Spring Boot

> **Status (Member 2 – Document Upload & Storage):** Fully implemented.

## Member 2 Module

Document upload and storage is complete. See the full setup guide at:
`docs/setup/member2-document-upload-storage.md`

### Quick start (H2 development profile – no MySQL credentials needed)

```powershell
# From the backend directory
.\run-dev.cmd
#   or, manually:
& "$env:TEMP\maven\apache-maven-3.9.6\bin\mvn.cmd" -f backend\pom.xml -DskipTests package
java -jar backend\target\doc-categorization-0.0.1-SNAPSHOT.jar --spring.profiles.active=dev
```

The `dev` profile (application-dev.properties) uses a local H2 file
database in `backend\data\` (metadata persists across restarts) and
stores uploaded files in `<repo>\storage\uploads`. No password is
required. The H2 console is at http://localhost:8080/h2-console
(JDBC URL: `jdbc:h2:file:./data/doc-categorization;MODE=MySQL`).

### Production / team configuration (MySQL – unchanged)

```powershell
# Windows PowerShell – from the project root
$env:JAVA_HOME    = 'C:\Program Files\Java\jdk-17'
$env:DB_PASSWORD  = 'your_mysql_password'
$env:DB_USERNAME  = 'root'   # or your app user

& "$env:TEMP\maven\apache-maven-3.9.6\bin\mvn.cmd" -f backend\pom.xml spring-boot:run
# API available at http://localhost:8080
```

Then open `frontend/pages/documents.html` in a browser.

---

## Overview

The Spring Boot backend serves as the main application server. It exposes REST APIs consumed by the frontend and communicates with the Python AI service for document classification and OCR.

## Technology

- Java 25 (LTS)
- Spring Boot 3.x
- Spring Security + OAuth2
- Spring Data JPA (MySQL)
- Apache PDFBox, Apache POI
- Maven

## Package Structure

```
com.college.doccategorization
├── config/           # SecurityConfig, CorsConfig, AppConfig
├── controller/       # REST controllers (@RestController)
├── service/          # Business logic interfaces and implementations
├── repository/       # Spring Data JPA repositories
├── entity/           # JPA entities mapped to database tables
├── dto/              # Request and response data transfer objects
├── security/         # JWT filters, OAuth2 handlers, UserDetailsService
├── exception/        # Custom exceptions and @ControllerAdvice handlers
└── util/             # File handling, text extraction, helper classes
```

## Running Locally

```bash
# From the backend/ directory
./mvnw spring-boot:run          # Linux / macOS
mvnw.cmd spring-boot:run        # Windows
```

Requires a running MySQL instance and `.env` values set. See the root README for full setup instructions.

## Running Tests

```bash
./mvnw test
```
