# AI Service – Python FastAPI

> **Status:** Initial scaffold. No ML models trained, no OCR configured.

## Overview

The Python FastAPI service handles all AI and document processing workloads:

- Text extraction from digital PDFs (via backend call or directly)
- OCR for scanned PDFs and images (Google Cloud Vision API)
- Document classification using TF-IDF + Logistic Regression / Naive Bayes
- Extensible structure for adding advanced ML models later

## Technology

- Python 3.11+
- FastAPI + Uvicorn
- Scikit-learn, Pandas, NumPy
- Google Cloud Vision API
- Pydantic v2

## Package Structure

```
app/
├── api/                  # FastAPI routers / route handlers
├── core/                 # App settings (pydantic-settings), startup events
├── schemas/              # Pydantic request and response models
├── services/             # Orchestration logic (calls preprocessing, ML, OCR)
├── preprocessing/        # Text cleaning, tokenisation, TF-IDF vectorisation
├── classification/       # ML classifier wrappers (sklearn pipelines)
├── ocr/                  # Google Vision API client wrapper
├── document_processing/  # PDF and image file handling
└── utils/                # Logging, file helpers, misc utilities
```

## Setup

```bash
python -m venv .venv
source .venv/bin/activate      # Linux / macOS
.venv\Scripts\activate         # Windows

pip install -r requirements.txt
cp .env.example .env           # then fill in your values
```

## Running

```bash
uvicorn main:app --reload --host 0.0.0.0 --port 8000
```

API docs: http://localhost:8000/docs

## Running Tests

```bash
pytest tests/
```

## Google Cloud Vision Setup (Future)

1. Enable the Vision API in your GCP project.
2. Create a service account with the **Cloud Vision API User** role.
3. Download the JSON key and store it outside this repository.
4. Set `GOOGLE_APPLICATION_CREDENTIALS` in `.env` to its absolute path.

Never commit the service-account JSON file.
