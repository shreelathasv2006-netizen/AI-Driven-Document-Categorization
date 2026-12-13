# Member 2 – Document Upload and Storage

## Module Functionality

This module handles the complete lifecycle of document files within the AI-Driven
Document Categorization system:

- Drag-and-drop / browse file upload from the browser
- Server-side validation: extension, MIME type and magic-byte signature checks
- Secure storage in a dedicated server-side filesystem directory
- Metadata persistence in MySQL via Spring Data JPA
- REST APIs for uploading, listing, downloading and deleting documents

---

## Project Structure (new files in this module)

```
backend/
  src/main/java/com/college/doccategorization/
    DocCategorizationApplication.java       – Spring Boot entry point
    config/
      SecurityConfig.java                   – Opens all endpoints (auth pending)
      StorageProperties.java                – @ConfigurationProperties for storage paths
      WebConfig.java                        – CORS settings for the REST API
    controller/
      DocumentController.java               – REST endpoints
    dto/
      DocumentResponse.java                 – API response shape
      UploadResponse.java                   – Upload result (single or batch)
    entity/
      Document.java                         – JPA entity / documents table
    exception/
      DocumentNotFoundException.java
      FileStorageException.java
      GlobalExceptionHandler.java
      InvalidFileException.java
    repository/
      DocumentRepository.java               – Spring Data JPA repository
    service/
      DocumentService.java                  – Business logic and orchestration
      FileStorageService.java               – Filesystem read/write
    util/
      FileValidationUtil.java               – Extension, MIME type, magic-byte checks

  src/test/java/com/college/doccategorization/
    controller/
      DocumentControllerIntegrationTest.java
    service/
      DocumentServiceTest.java
      FileStorageServiceTest.java
    util/
      FileValidationUtilTest.java

  src/test/resources/
    application.properties                  – H2 in-memory test database

database/
  schema/
    001_documents.sql                       – CREATE TABLE statement for MySQL

frontend/
  index.html                               – Home page with link to Documents page
  pages/
    documents.html                         – Upload UI + document list
  assets/
    css/
      documents.css                        – Module styles (design tokens from main.css)
    js/
      documents.js                         – Upload, progress, notifications, table
```

---

## Required Dependencies (added to pom.xml)

- `com.h2database:h2` (test scope) – in-memory database for unit/integration tests
- All other dependencies (Spring Boot Web, JPA, Security, MySQL, PDFBox, POI) were
  already present in the project pom.xml.

---

## MySQL Database Setup

### 1. Create the schema

```sql
CREATE DATABASE IF NOT EXISTS doc_categorization
  CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;
```

### 2. Create a dedicated application user (recommended)

```sql
CREATE USER 'docapp'@'localhost' IDENTIFIED BY 'change_me';
GRANT ALL PRIVILEGES ON doc_categorization.* TO 'docapp'@'localhost';
FLUSH PRIVILEGES;
```

### 3. Create the documents table

Run the script provided at `database/schema/001_documents.sql` against the
`doc_categorization` database:

```bash
mysql -u root -p doc_categorization < database/schema/001_documents.sql
```

Alternatively, leave `spring.jpa.hibernate.ddl-auto=update` (the default set in
`application.properties`) and Spring will create the table automatically on first
startup.

---

## Database Configuration

Connection parameters are read from environment variables. Never commit
credentials to version control.

| Variable       | Description                    | Default          |
|----------------|--------------------------------|------------------|
| `DB_HOST`      | MySQL hostname                 | `localhost`      |
| `DB_PORT`      | MySQL port                     | `3306`           |
| `DB_NAME`      | Schema / database name         | `doc_categorization` |
| `DB_USERNAME`  | MySQL username                 | `root`           |
| `DB_PASSWORD`  | MySQL password                 | *(empty)*        |

Set them before starting the application, e.g.:

```powershell
# Windows PowerShell
$env:DB_PASSWORD = "your_password"
$env:DB_USERNAME = "docapp"
```

```bash
# Linux / macOS / bash
export DB_PASSWORD="your_password"
export DB_USERNAME="docapp"
```

---

## File Storage Configuration

| Property               | Environment variable | Default          |
|------------------------|----------------------|------------------|
| `app.storage.uploads`  | `STORAGE_ROOT`       | `./storage/uploads` |

Files are stored outside the web-server's static resource folder. The uploads
directory is created automatically on startup.

---

## How to Run the Spring Boot Application

### Prerequisites

- Java 17 (or later)
- Maven 3.8+ on `PATH` **or** use the downloaded Maven:
  ```
  C:\Users\Dell\AppData\Local\Temp\maven\apache-maven-3.9.6\bin\mvn.cmd
  ```
- MySQL 8.0 running and the `doc_categorization` schema created

### Steps

```powershell
# 1. Set database credentials
$env:DB_PASSWORD = "your_mysql_password"

# 2. Start the application
cd backend
mvn spring-boot:run
# or, using the packaged jar:
java -jar target/doc-categorization-0.0.1-SNAPSHOT.jar
```

The API will be available at `http://localhost:8080`.

---

## How to Open and Use the Frontend

No build step is needed.

1. Start the Spring Boot backend (above).
2. Open `frontend/pages/documents.html` in any modern browser
   (Chrome, Edge, Firefox, Safari).
3. The page connects to `http://localhost:8080/api/documents`.

---

## REST API Endpoints

All paths are relative to `http://localhost:8080`.

| Method | Path                              | Description                               |
|--------|-----------------------------------|-------------------------------------------|
| POST   | `/api/documents/upload`           | Upload a single document                  |
| POST   | `/api/documents/upload-multiple`  | Upload multiple documents at once         |
| GET    | `/api/documents`                  | List all uploaded document metadata       |
| GET    | `/api/documents/{id}`             | Get metadata for one document             |
| GET    | `/api/documents/{id}/download`    | Download the stored file                  |
| DELETE | `/api/documents/{id}`             | Delete the document and its file          |

### Upload – single (POST /api/documents/upload)

Request: `multipart/form-data`, field name `file`.

```json
{
  "status": "SUCCESS",
  "message": "Document uploaded successfully.",
  "document": {
    "id": 1,
    "originalFilename": "report.pdf",
    "fileType": "application/pdf",
    "fileExtension": "pdf",
    "fileSize": 20480,
    "uploadDate": "2026-12-08T14:30:00",
    "downloadUrl": "/api/documents/1/download"
  }
}
```

### Upload – multiple (POST /api/documents/upload-multiple)

Request: `multipart/form-data`, field name `files` (repeated).

```json
{
  "status": "PARTIAL",
  "documents": [ { "id": 2, ... } ],
  "failed": [
    { "filename": "bad.exe", "reason": "Unsupported file format..." }
  ]
}
```

Possible `status` values: `SUCCESS`, `PARTIAL`, `FAILED`.

### Error responses

All errors return a standard JSON body:

```json
{
  "timestamp": "2026-12-08T14:30:00",
  "status": 400,
  "error": "Bad Request",
  "message": "The file is not a valid PDF document."
}
```

---

## File Validation Rules

| Check             | Detail                                                       |
|-------------------|--------------------------------------------------------------|
| Allowed formats   | `.pdf`, `.docx`, `.jpg`, `.jpeg`, `.png`                     |
| Max size          | 10 MB per file                                               |
| Empty file        | Rejected                                                     |
| Extension check   | Extracted from the original filename, lowercased             |
| MIME type check   | Declared MIME must match the extension                       |
| Magic bytes       | PDF (`%PDF`), PNG (PNG header), JPEG (FFD8FF), DOCX (PK + OOXML) |
| Filename safety   | Directory separators and control characters are stripped     |
| Stored filename   | UUID-based, never derived from client input                  |

---

## Testing

### Run all tests (38 tests, all pass)

```powershell
# From the project root
$env:JAVA_HOME = 'C:\Program Files\Java\jdk-17'
& "$env:TEMP\maven\apache-maven-3.9.6\bin\mvn.cmd" -f backend\pom.xml clean test
```

### Test coverage

| Test class                            | Tests | Covers                                     |
|---------------------------------------|-------|--------------------------------------------|
| `FileValidationUtilTest`              | 12    | Valid files, rejection rules, edge cases   |
| `FileStorageServiceTest`              | 6     | Store, load, delete, path traversal        |
| `DocumentServiceTest`                 | 7     | Upload, batch, delete, error propagation   |
| `DocumentControllerIntegrationTest`   | 13    | Full HTTP round-trips with H2 + mock store |

### Manual curl tests

```bash
# Upload a PDF
curl -F "file=@/path/to/sample.pdf" http://localhost:8080/api/documents/upload

# List all documents
curl http://localhost:8080/api/documents

# Download document 1
curl -OJ http://localhost:8080/api/documents/1/download

# Delete document 1
curl -X DELETE http://localhost:8080/api/documents/1

# Try uploading an unsupported file (expect HTTP 400)
curl -F "file=@/path/to/bad.exe" http://localhost:8080/api/documents/upload
```

---

## Integration Requirements for Other Members

- The `documents` table is created by `database/schema/001_documents.sql` or
  automatically via `spring.jpa.hibernate.ddl-auto=update`.
- The uploads directory defaults to `./storage/uploads` relative to the working
  directory; set `STORAGE_ROOT` to override.
- Security is currently open (all endpoints permitted). Member responsible for
  authentication should update `SecurityConfig.java` to add route-level rules.
- The AI categorization service (Member 3/4) can read the stored file by calling
  `GET /api/documents/{id}/download` or by accessing the stored file path from the
  `documents` table directly.
