# AI-Driven Document Categorization and Retrieval System for Colleges

> **Project status:** Initial setup complete. Application features have not yet been implemented.

---

## Project Overview

This is a web-based application that automatically processes college documents — extracts their text content, categorises them using machine learning, stores them securely, and makes them searchable and retrievable through a clean interface.

The system is designed to reduce the manual overhead of organising college documents such as circulars, examination papers, administrative notices, syllabi, and research publications.

---

## Project Objectives

- Provide a central, searchable repository for college documents.
- Automate document classification using AI/ML to eliminate manual tagging.
- Extract text from both digital PDFs and scanned/image-based documents (via OCR).
- Support secure access with username/password and Google Login.
- Give administrators an oversight dashboard for documents, users, and categories.

---

## Key Planned Functionalities

| Feature | Description |
|---|---|
| Document Upload | Upload PDF, JPG, JPEG, and PNG files through the web interface |
| Text Extraction | Automatic text extraction from digital PDFs using Apache PDFBox |
| OCR | Google Cloud Vision API for scanned documents and images |
| AI Categorisation | TF-IDF + Logistic Regression / Naive Bayes for classification |
| Document Storage | Structured file storage with metadata in MySQL |
| Search & Retrieval | Full-text search over extracted document content and metadata |
| User Authentication | Username/password and Google OAuth 2.0 login |
| Document Preview | In-browser preview and download of stored documents |
| Admin Dashboard | Manage documents, users, categories, and system settings |

---

## Technology Stack

### Frontend
- HTML5, CSS3, JavaScript (Vanilla)

### Backend
- Java 25 (LTS), Spring Boot 3.x
- Spring Security, Spring Data JPA, Spring OAuth2 Client
- Apache PDFBox (PDF extraction), Apache POI (Word extraction)
- Maven

### AI / ML Service
- Python, FastAPI, Uvicorn
- Scikit-learn (TF-IDF, Logistic Regression, Naive Bayes)
- Pandas, NumPy
- Google Cloud Vision API (OCR)

### Database
- MySQL 8.x

### Authentication
- Username and password (Spring Security)
- Google Login (OAuth 2.0)

### Communication
- REST APIs between all three tiers (Frontend ↔ Spring Boot ↔ FastAPI)

---

## System Architecture Overview

```
┌─────────────────────────────────────────────────────────────┐
│                        Browser                              │
│              HTML5 / CSS3 / JavaScript Frontend             │
└──────────────────────────┬──────────────────────────────────┘
                           │  REST API (HTTP/JSON)
                           ▼
┌─────────────────────────────────────────────────────────────┐
│                   Spring Boot Backend                        │
│    Controllers → Services → Repositories → MySQL DB         │
│    Spring Security  |  OAuth2  |  PDFBox  |  POI            │
└─────────────┬───────────────────────────────────────────────┘
              │  REST API (HTTP/JSON)
              ▼
┌─────────────────────────────────────────────────────────────┐
│                  Python FastAPI AI Service                   │
│   Text Extraction  |  OCR (Google Vision)  |  Classification│
│   TF-IDF  |  Logistic Regression / Naive Bayes              │
└─────────────────────────────────────────────────────────────┘
              │
              ▼ (Future)
┌─────────────────────────────────────────────────────────────┐
│              Google Cloud Vision API                         │
│              (OCR for scanned PDFs / images)                 │
└─────────────────────────────────────────────────────────────┘
```

---

## Project Folder Structure

```
AI-Driven-Document-Categorization/
│
├── frontend/                      # Static HTML/CSS/JS frontend
│   ├── assets/
│   │   ├── css/                   # Stylesheets
│   │   ├── js/                    # JavaScript modules
│   │   └── images/                # Static image assets
│   ├── components/                # Reusable UI components
│   ├── pages/                     # Individual page files
│   └── index.html                 # Application shell
│
├── backend/                       # Spring Boot Java backend
│   ├── src/
│   │   ├── main/
│   │   │   ├── java/com/college/doccategorization/
│   │   │   │   ├── config/        # Security, CORS, MVC config
│   │   │   │   ├── controller/    # REST controllers
│   │   │   │   ├── service/       # Business logic
│   │   │   │   ├── repository/    # Spring Data JPA repos
│   │   │   │   ├── entity/        # JPA entities
│   │   │   │   ├── dto/           # Request / response DTOs
│   │   │   │   ├── security/      # Auth filters and helpers
│   │   │   │   ├── exception/     # Custom exceptions and handlers
│   │   │   │   └── util/          # Utility classes
│   │   │   └── resources/
│   │   │       └── application.properties
│   │   └── test/java/             # Unit and integration tests
│   ├── pom.xml
│   └── README.md
│
├── ai-service/                    # Python FastAPI AI/ML service
│   ├── app/
│   │   ├── api/                   # FastAPI route handlers
│   │   ├── core/                  # App configuration and settings
│   │   ├── schemas/               # Pydantic request/response models
│   │   ├── services/              # Business logic (ML, OCR, extraction)
│   │   ├── preprocessing/         # Text cleaning and feature engineering
│   │   ├── classification/        # ML model wrappers
│   │   ├── ocr/                   # Google Vision OCR integration
│   │   ├── document_processing/   # PDF / image processing
│   │   └── utils/                 # Helper utilities
│   ├── models/                    # Trained ML model artifacts (not committed)
│   ├── tests/                     # Pytest test suite
│   ├── main.py                    # FastAPI application entry point
│   ├── requirements.txt
│   ├── .env.example
│   └── README.md
│
├── database/
│   ├── schema/                    # DDL scripts (CREATE TABLE …)
│   ├── migrations/                # Versioned migration scripts
│   └── seed/                      # Sample / seed data scripts
│
├── storage/                       # Runtime document storage (not committed)
│   ├── uploads/                   # Raw uploaded files
│   ├── processed/                 # Extracted text and processed output
│   └── temporary/                 # Temporary OCR working files
│
├── docs/
│   ├── architecture/              # Architecture diagrams and decisions
│   ├── api/                       # API documentation and contracts
│   ├── database/                  # ER diagrams and schema notes
│   └── setup/                     # Environment and deployment guides
│
├── .gitignore
├── .env.example                   # Root environment variable template
└── README.md
```

---

## Prerequisites

Before setting up the development environment, install the following.

| Tool | Version | Purpose |
|---|---|---|
| JDK | 25 (LTS) | Spring Boot backend |
| Maven | 3.9+ | Java build tool |
| Python | 3.11+ | AI service |
| MySQL | 8.0+ | Database |
| Git | Any | Version control |
| VS Code or IntelliJ | Any | IDE |

---

## Development Environment Setup

### 1. Clone the repository

```bash
git clone https://github.com/<your-org>/AI-Driven-Document-Categorization.git
cd AI-Driven-Document-Categorization
```

### 2. Configure environment variables

```bash
# Root level
cp .env.example .env

# AI service level
cp ai-service/.env.example ai-service/.env
```

Edit both `.env` files and fill in your local values. See the sections below for each service.

### 3. Create the MySQL database

```sql
CREATE DATABASE doc_categorization CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;
```

### 4. Set up the Python virtual environment

```bash
cd ai-service
python -m venv .venv

# Activate (Windows)
.venv\Scripts\activate

# Activate (Linux / macOS)
source .venv/bin/activate

pip install -r requirements.txt
```

---

## Starting the Services

### Frontend

Open `frontend/index.html` in a browser directly, or serve with any static server:

```bash
# Using Python
python -m http.server 3000 --directory frontend
```

Then open `http://localhost:3000`.

### Backend (Spring Boot)

```bash
cd backend
./mvnw spring-boot:run
```

The API will be available at `http://localhost:8080`.

> On Windows use `mvnw.cmd spring-boot:run`.

### AI Service (FastAPI)

```bash
cd ai-service
# Activate virtual environment first
uvicorn main:app --reload --host 0.0.0.0 --port 8000
```

API documentation: `http://localhost:8000/docs`

---

## Database Configuration

The Spring Boot backend connects to MySQL using the following environment variables. Set these in your root `.env` file.

| Variable | Description | Default |
|---|---|---|
| `DB_HOST` | MySQL hostname | `localhost` |
| `DB_PORT` | MySQL port | `3306` |
| `DB_NAME` | Database / schema name | `doc_categorization` |
| `DB_USERNAME` | MySQL username | `root` |
| `DB_PASSWORD` | MySQL password | _(empty)_ |

Database schema DDL scripts will be placed in `database/schema/`. Versioned migration scripts will go in `database/migrations/`.

---

## Google Cloud Vision OCR Integration (Future Implementation)

OCR support for scanned documents and image files will be provided through the Google Cloud Vision API.

**Configuration steps (to be completed during OCR implementation):**

1. Create a Google Cloud project and enable the Vision API.
2. Create a service account and download the JSON key.
3. Place the JSON key outside the repository, or use Google's Application Default Credentials.
4. Set the environment variable:
   ```
   GOOGLE_APPLICATION_CREDENTIALS=/absolute/path/to/service-account.json
   GOOGLE_CLOUD_PROJECT=your-gcp-project-id
   ```
5. The initial quota is provided within Google Cloud's free tier allowance.

**Important:** Never commit the service-account JSON file to Git. It is listed in `.gitignore`.

---

## Git Workflow Guidelines

### Branch naming

| Branch | Purpose |
|---|---|
| `main` | Stable, production-ready code |
| `develop` | Integration branch |
| `feature/<name>` | New feature work |
| `bugfix/<name>` | Bug fixes |
| `hotfix/<name>` | Urgent production fixes |

### Commit message format

```
<type>(<scope>): <short summary>

Types: feat, fix, docs, style, refactor, test, chore
```

**Examples:**
```
feat(auth): add Google OAuth2 login
fix(ocr): handle empty image response from Vision API
docs(readme): update setup instructions
```

### Pull request process

1. Create a feature branch from `develop`.
2. Implement and test your changes.
3. Open a pull request targeting `develop`.
4. At least one reviewer must approve before merging.
5. Squash-merge to keep history clean.

---

## Notes

- The `.env` file is excluded from version control. Use `.env.example` as the template.
- Never commit Google Cloud service-account JSON files or any other credentials.
- Uploaded documents and trained ML model binaries are excluded from Git. Manage large model files with Git LFS or DVC when needed.
- This README will be updated as the project progresses through its development phases.
