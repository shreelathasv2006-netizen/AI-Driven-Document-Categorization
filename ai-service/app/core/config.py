"""
Application settings loaded from environment variables (and from a .env file
when python-dotenv is installed and a .env file is present).

Usage:
    from app.core.config import settings
    print(settings.ocr_provider)
"""

from functools import lru_cache
from pydantic_settings import BaseSettings, SettingsConfigDict


class Settings(BaseSettings):
    """
    All configurable values for the AI service.

    Fields with defaults are optional. Fields without defaults must be
    supplied through the environment (or .env) before the service starts.
    """

    # -------------------------------------------------------------------------
    # Service
    # -------------------------------------------------------------------------
    ai_service_host: str = "0.0.0.0"
    ai_service_port: int = 8000
    ai_service_reload: bool = False

    # -------------------------------------------------------------------------
    # Google Cloud Vision API
    # GOOGLE_APPLICATION_CREDENTIALS must point to a service-account JSON file.
    # Set this environment variable before starting the service.
    # Never hardcode the path or file contents here.
    # -------------------------------------------------------------------------
    google_cloud_project: str = ""
    google_application_credentials: str = ""

    # -------------------------------------------------------------------------
    # OCR configuration
    # -------------------------------------------------------------------------
    ocr_provider: str = "google_vision"
    ocr_language: str = "en"

    # -------------------------------------------------------------------------
    # Backend URL (Spring Boot)
    # -------------------------------------------------------------------------
    backend_base_url: str = "http://localhost:8080"

    # -------------------------------------------------------------------------
    # Storage
    # -------------------------------------------------------------------------
    storage_root: str = "./storage"

    # -------------------------------------------------------------------------
    # Pydantic v2 settings config
    # -------------------------------------------------------------------------
    model_config = SettingsConfigDict(
        env_file=".env",
        env_file_encoding="utf-8",
        case_sensitive=False,
        extra="ignore",
    )


@lru_cache
def get_settings() -> Settings:
    """
    Returns the cached settings instance.
    Use as a FastAPI dependency or call directly:
        settings = get_settings()
    """
    return Settings()


# Module-level singleton for convenience in non-FastAPI code
settings: Settings = get_settings()
