"""
Application configuration for the AI service.

Centralises project-relative paths so that every module resolves the
dataset, model artifacts and storage locations the same way.

All paths can be overridden through environment variables:
    AI_DATASET_PATH   - path to the labelled CSV dataset
    AI_MODEL_DIR      - directory where trained model artifacts are saved
    AI_MODEL_FILENAME - filename of the saved classifier pipeline
"""

from __future__ import annotations

import os
from pathlib import Path

# app/core/config.py -> app/core -> app -> ai-service
PROJECT_ROOT = Path(__file__).resolve().parents[2]

DEFAULT_DATASET_PATH = PROJECT_ROOT / "dataset" / "documents.csv"
DEFAULT_MODEL_DIR = PROJECT_ROOT / "models"
DEFAULT_MODEL_FILENAME = "document_classifier.joblib"


class Settings:
    """Simple settings object with environment-variable overrides."""

    def __init__(self) -> None:
        self.dataset_path = Path(
            os.environ.get("AI_DATASET_PATH", str(DEFAULT_DATASET_PATH))
        )
        model_dir = os.environ.get("AI_MODEL_DIR", str(DEFAULT_MODEL_DIR))
        self.model_dir = Path(model_dir)
        self.model_filename = os.environ.get(
            "AI_MODEL_FILENAME", DEFAULT_MODEL_FILENAME
        )

        # --- OCR (Tesseract) ------------------------------------------------
        # OCR_LANGUAGE: Tesseract language code (e.g. 'eng'); note this is a
        # Tesseract code, not a BCP-47 tag.
        self.ocr_language = os.environ.get("OCR_LANGUAGE", "eng")
        # Render DPI for rasterizing scanned PDF pages before OCR.
        self.ocr_dpi = int(os.environ.get("OCR_DPI", "200"))
        # Optional explicit path to the Tesseract executable. When unset,
        # pytesseract resolves 'tesseract' from PATH.
        tesseract_cmd = os.environ.get("TESSERACT_CMD", "")
        self.tesseract_cmd = tesseract_cmd if tesseract_cmd else None

        # Maximum accepted upload size for POST /api/v1/extract, in bytes.
        # Default 50 MB, matching the Spring Boot backend limit
        # (MAX_FILE_SIZE=50MB). Oversized uploads are rejected with 413
        # before any extraction runs.
        self.max_upload_bytes = int(
            os.environ.get("MAX_UPLOAD_BYTES", str(50 * 1024 * 1024))
        )

    @property
    def model_path(self) -> Path:
        return self.model_dir / self.model_filename


settings = Settings()
