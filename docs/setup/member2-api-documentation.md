# Member 2 – API Documentation: Document Upload and Storage

## Overview

All endpoints live under the base URL **`http://localhost:8080`** and are
implemented in
`backend/src/main/java/com/college/doccategorization/controller/DocumentController.java`.

Allowed file formats: **PDF, DOCX, JPG, JPEG, PNG**. Maximum size: **10 MB per
file**. Validation happens on the server (extension, MIME type and file
signature), so renaming or mislabeling a file will not bypass it.

---

## Endpoints

### 1. POST /api/documents/upload

Uploads a single document.

- **Content-Type:** `multipart/form-data`
- **Form field:** `file` (type: file)

**Success response (200 OK):**

```json
{
  "status": "SUCCESS",
  "message": "Document uploaded successfully.",
  "document": {
    "id": 1,
    "originalFilename": "sample.pdf",
    "fileType": "application/pdf",
    "fileExtension": "pdf",
    "fileSize": 12345,
    "uploadDate": "2026-12-08T15:41:35",
    "downloadUrl": "/api/documents/1/download"
  }
}
```

**Error response (400 Bad Request)** — unsupported type, empty file,
file larger than 10 MB, or file content does not match its extension:

```json
{
  "timestamp": "2026-12-08T15:41:36.153",
  "status": 400,
  "error": "Bad Request",
  "message": "File 'malware.exe' has an unsupported format. Allowed formats are PDF, DOCX, JPG, JPEG and PNG."
}
```

---

### 2. POST /api/documents/upload-multiple

Uploads several documents in one request.

- **Content-Type:** `multipart/form-data`
- **Form field:** `files` (type: file) — repeated once per file, always with
  the **same field name**

**Success response (200 OK)** — `status` is `SUCCESS` (all files stored),
`PARTIAL` (some stored, some rejected) or `FAILED` (all rejected):

```json
{
  "status": "PARTIAL",
  "documents": [
    {
      "id": 5,
      "originalFilename": "multi-a.pdf",
      "fileType": "application/pdf",
      "fileExtension": "pdf",
      "fileSize": 50,
      "uploadDate": "2026-12-08T15:41:50",
      "downloadUrl": "/api/documents/5/download"
    }
  ],
  "failed": [
    {
      "filename": "multi-c.txt",
      "reason": "File 'multi-c.txt' has an unsupported format. Allowed formats are PDF, DOCX, JPG, JPEG and PNG."
    }
  ]
}
```

---

### 3. GET /api/documents

Returns the metadata of every uploaded document. Empty database returns `[]`.

**Success response (200 OK):**

```json
[
  {
    "id": 1,
    "originalFilename": "sample.pdf",
    "fileType": "application/pdf",
    "fileExtension": "pdf",
    "fileSize": 12345,
    "uploadDate": "2026-12-08T15:41:35",
    "downloadUrl": "/api/documents/1/download"
  }
]
```

---

### 4. GET /api/documents/{id}

Returns the metadata of one document.

**Success response (200 OK):** single document object (same shape as the
list items).

**Error response (404 Not Found):**

```json
{
  "timestamp": "2026-12-08T15:41:36",
  "status": 404,
  "error": "Not Found",
  "message": "Document with id 999 was not found."
}
```

---

### 5. GET /api/documents/{id}/download

Downloads the stored file. Returns the original bytes with
`Content-Disposition: attachment; filename="<original filename>"`.

- **200 OK:** binary file content
- **404 Not Found:** id does not exist

---

### 6. DELETE /api/documents/{id}

Deletes the document's database record and its stored file.

**Success response (200 OK):**

```json
{
  "status": "SUCCESS",
  "message": "Document deleted successfully.",
  "id": 1
}
```

**Error response (404 Not Found):** id does not exist (see request 4).

---

## Response field reference

| Field | Meaning |
|---|---|
| `id` | Database id of the document |
| `originalFilename` | Sanitised original filename |
| `fileType` | Verified MIME type |
| `fileExtension` | Lowercase extension, e.g. `pdf` |
| `fileSize` | Size in bytes |
| `uploadDate` | Upload timestamp (server time) |
| `downloadUrl` | Relative path for downloading the file |

Internal fields (`storedFilename`, `file_path`, absolute storage locations)
are never returned by the API.

---

## Testing with Postman

### Importing the collection

1. Open Postman (desktop app or web, https://www.postman.com).
2. Click **Import** (top left) → **File**.
3. Select
   `postman/AI-Driven-Document-Categorization-Member-2.postman_collection.json`
   from this repository.
4. The collection **"AI Driven Document Categorization - Member 2"** appears
   in your Collections sidebar with the six requests in execution order.

Alternatively, from a terminal in the repository root:

```bash
postman collection import postman/AI-Driven-Document-Categorization-Member-2.postman_collection.json
```
(requires the Postman CLI).

### Collection variables

| Variable | Default | Purpose |
|---|---|---|
| `baseUrl` | `http://localhost:8080` | Backend base URL |
| `documentId` | `1` | Used by requests 4, 5, 6; updated automatically after each successful single upload |

### Running the requests in order

Start the backend first (see below). Then send the requests top to bottom:

1. **Upload Single Document** — in the Body tab, select a valid PDF/DOCX/JPG/PNG
   file in the `file` field. On success, the test script stores the new
   document's id in `documentId`.
2. **Upload Multiple Documents** — select two or more files in the `files`
   fields. Include a `.txt` file to see a `PARTIAL` response.
3. **List All Documents** — verify your uploads appear.
4. **Get Document By Id** — uses the saved `documentId`.
5. **Download Document** — use **Send and Download** (arrow next to Send) to
   save the file and confirm it matches the original.
6. **Delete Document** — removes the document; send request 4 again to
   confirm it now returns 404.

### Built-in tests

Every request carries test scripts (visible in the **Scripts → Post-response**
tab) that assert:

- `POST /upload` → 200, `status = SUCCESS`, document metadata present,
  download URL matches the returned id
- `POST /upload-multiple` → 200, status one of SUCCESS/PARTIAL/FAILED, every
  saved document has an id, every failed file has a reason
- `GET /api/documents` → 200, array of valid documents, no internal storage
  fields (`storedFilename`, `filePath`) exposed
- `GET /{id}` → 200 with matching id (or 404 with a clear message)
- `GET /{id}/download` → 200 with a non-empty body and
  `Content-Disposition: attachment` (or 404)
- `DELETE /{id}` → 200 with `SUCCESS` and the deleted id (or 404)

Run the whole collection with **Collection Runner** (… → Run collection) or:

```bash
postman run postman/AI-Driven-Document-Categorization-Member-2.postman_collection.json
```

Note for the Runner: file-type form fields cannot be attached automatically,
so run requests 1–2 manually after selecting files, or temporarily point
`documentId` at an existing document for requests 4–6.

### Negative test cases to try manually

| Request | File to attach | Expected |
|---|---|---|
| 1 | `notes.exe` (any executable) | 400, "unsupported format" |
| 1 | empty 0-byte `.pdf` | 400, "file is empty" |
| 1 | a file larger than 10 MB | 400, "larger than the maximum permitted size" |
| 1 | a text file renamed to `.pdf` | 400, "not a valid PDF document" |
| 4 | id `99999` | 404 |
| 5 | id `99999` | 404 |
| 6 | id `99999` | 404 |

---

## Starting the backend before testing

```powershell
$env:JAVA_HOME   = 'C:\Program Files\Java\jdk-17'
$env:DB_PASSWORD = '<your MySQL password>'
& "$env:TEMP\maven\apache-maven-3.9.6\bin\mvn.cmd" -f backend\pom.xml spring-boot:run
```

The API is then reachable at `http://localhost:8080`. No credentials or
secrets are stored in the Postman collection; the database password stays in
your environment.
