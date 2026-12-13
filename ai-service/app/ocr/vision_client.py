"""
Google Cloud Vision API client wrapper.

Authentication:
    Set GOOGLE_APPLICATION_CREDENTIALS to the absolute path of your
    service-account JSON file before starting the service. The Google
    client library picks this up automatically.

    Alternatively, use Application Default Credentials (ADC) on Google
    Cloud infrastructure (Cloud Run, GKE, Compute Engine).

    Do NOT hardcode the JSON key contents here.

Lazy initialisation:
    The Vision API client is created on the first call to get_vision_client()
    and reused across requests. If credentials are not configured, an
    ImportError/EnvironmentError is raised with a helpful message.
"""

import os
import logging
from typing import Optional

logger = logging.getLogger(__name__)

# Module-level client singleton — initialised lazily
_vision_client = None


def get_vision_client():
    """
    Returns the Google Cloud Vision ImageAnnotatorClient, initialising it
    on first call.

    Raises:
        RuntimeError: if the google-cloud-vision library is unavailable or
                      if credentials are not configured.
    """
    global _vision_client

    if _vision_client is not None:
        return _vision_client

    try:
        from google.cloud import vision  # type: ignore
    except ImportError as e:
        raise RuntimeError(
            "google-cloud-vision is not installed. "
            "Run: pip install google-cloud-vision"
        ) from e

    credentials_path = os.environ.get("GOOGLE_APPLICATION_CREDENTIALS", "")
    if not credentials_path:
        logger.warning(
            "GOOGLE_APPLICATION_CREDENTIALS is not set. "
            "Google Vision API calls will fail unless Application Default "
            "Credentials are configured on the host."
        )
    elif not os.path.isfile(credentials_path):
        logger.warning(
            "GOOGLE_APPLICATION_CREDENTIALS points to a file that does not "
            "exist: %s", credentials_path
        )

    try:
        _vision_client = vision.ImageAnnotatorClient()
        logger.info("Google Cloud Vision client initialised.")
    except Exception as e:
        raise RuntimeError(
            f"Failed to initialise Google Cloud Vision client: {e}. "
            "Check that GOOGLE_APPLICATION_CREDENTIALS is set correctly."
        ) from e

    return _vision_client


def is_credentials_configured() -> bool:
    """
    Returns True when GOOGLE_APPLICATION_CREDENTIALS points to an existing file,
    or when Application Default Credentials appear to be available.
    """
    path = os.environ.get("GOOGLE_APPLICATION_CREDENTIALS", "")
    if path and os.path.isfile(path):
        return True
    # ADC might be available even without the env var (e.g. gcloud auth)
    adc_path = os.path.expanduser("~/.config/gcloud/application_default_credentials.json")
    return os.path.isfile(adc_path)


def reset_client() -> None:
    """
    Resets the client singleton. Used in tests to inject a fresh/mock client.
    """
    global _vision_client
    _vision_client = None
