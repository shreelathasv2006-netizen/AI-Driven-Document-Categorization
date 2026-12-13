"""
Shared pytest fixtures for the AI service test suite.
"""

import pytest
from fastapi.testclient import TestClient
from unittest.mock import MagicMock, patch

from main import app


@pytest.fixture(scope="session")
def client():
    """FastAPI test client, shared across the entire test session."""
    with TestClient(app) as c:
        yield c


@pytest.fixture
def mock_vision_client():
    """
    Returns a MagicMock that replicates the Google Vision API client interface.
    Injected into OcrService tests so no real credentials are needed.
    """
    mock = MagicMock()

    # Default: document_text_detection returns a response with text
    annotation           = MagicMock()
    annotation.text      = "Mock OCR text from Google Vision."
    full_annotation      = MagicMock()
    full_annotation.text = "Mock OCR text from Google Vision."

    response                      = MagicMock()
    response.error.message        = ""   # no error
    response.full_text_annotation = full_annotation

    mock.document_text_detection.return_value = response

    return mock


@pytest.fixture
def mock_vision_client_empty():
    """Vision client mock that returns no text (empty / blank document)."""
    mock                                   = MagicMock()
    response                               = MagicMock()
    response.error.message                 = ""
    response.full_text_annotation.text     = ""
    mock.document_text_detection.return_value = response
    return mock


@pytest.fixture
def mock_vision_client_error():
    """Vision client mock that returns an API-level error."""
    mock                               = MagicMock()
    response                           = MagicMock()
    response.error.message             = "PERMISSION_DENIED: API key not valid."
    mock.document_text_detection.return_value = response
    return mock
