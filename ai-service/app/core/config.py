
"""
Application configuration for the AI service.

Supports AI/ML classification, Tesseract OCR, and backend integration.
Environment variables can override the defaults.
"""

from functools import lru_cache
from pathlib import Path

from pydantic_settings import BaseSettings, SettingsConfigDict


# app/core/config.py -> app/core -> app -> ai-service
PROJECT_ROOT = Path(__file__).resolve().parents[2]

DEFAULT_DATASET_PATH = PROJECT_ROOT / "dataset" / "documents.csv"
DEFAULT_MODEL_DIR = PROJECT_ROOT / "models"
DEFAULT_MODEL_FILENAME = "document_classifier.joblib"


class Settings(BaseSettings):
    # ------------------------------------------------------------------
    # AI/ML classification
    # ------------------------------------------------------------------
    dataset_path: Path = DEFAULT_DATASET_PATH
    model_dir: Path = DEFAULT_MODEL_DIR
    model_filename: str = DEFAULT_MODEL_FILENAME

    @property
    def model_path(self) -> Path:
        return self.model_dir / self.model_filename

    # ------------------------------------------------------------------
    # Service
    # ------------------------------------------------------------------
    ai_service_host: str = "0.0.0.0"
    ai_service_port: int = 8000
    ai_service_reload: bool = False

    # ------------------------------------------------------------------
    # OCR
    # Tesseract remains the default provider for Member 4 integration.
    # ------------------------------------------------------------------
    ocr_provider: str = "tesseract"
    ocr_language: str = "eng"
    ocr_dpi: int = 200
    tesseract_cmd: str | None = None

    max_upload_bytes: int = 50 * 1024 * 1024

    # ------------------------------------------------------------------
    # Google Cloud Vision (optional; not the default OCR provider)
    # ------------------------------------------------------------------
    google_cloud_project: str = ""
    google_application_credentials: str = ""

    # ------------------------------------------------------------------
    # Backend integration
    # ------------------------------------------------------------------
    backend_base_url: str = "http://localhost:8080"

    # ------------------------------------------------------------------
    # Storage
    # ------------------------------------------------------------------
    storage_root: str = "./storage"

    # ------------------------------------------------------------------
    # Environment configuration
    # ------------------------------------------------------------------
    model_config = SettingsConfigDict(
        env_file=".env",
        env_file_encoding="utf-8",
        case_sensitive=False,
        extra="ignore",
    )


@lru_cache
def get_settings() -> Settings:
    return Settings()


settings: Settings = get_settings()
