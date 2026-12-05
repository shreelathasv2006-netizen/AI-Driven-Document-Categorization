"""
Integration tests for the FastAPI OCR router.

Uses FastAPI's TestClient (synchronous) and mocks OcrService
so no real Google credentials are needed.
"""

import io
import pytest
from unittest.mock import patch, MagicMock

from app.ocr.ocr_service import OcrResult


class TestOcrExtractEndpoint:
    """Tests for POST /api/v1/ocr/extract."""

    def _mock_ocr_success(self):
        mock_service = MagicMock()
        mock_service.extract_text.return_value = OcrResult(
            text="Extracted text from document.", status="success"
        )
        return mock_service

    def _mock_ocr_empty(self):
        mock_service = MagicMock()
        mock_service.extract_text.return_value = OcrResult(
            text=None, status="empty"
        )
        return mock_service

    def _mock_ocr_error(self):
        mock_service = MagicMock()
        mock_service.extract_text.return_value = OcrResult(
            text=None, status="error", error="Vision API error"
        )
        return mock_service

    # ------------------------------------------------------------------

    def test_successful_jpeg_extraction(self, client):
        with patch("app.api.ocr._get_ocr_service", return_value=self._mock_ocr_success()):
            response = client.post(
                "/api/v1/ocr/extract",
                files={"file": ("scan.jpg", io.BytesIO(b"fake-jpeg"), "image/jpeg")},
            )

        assert response.status_code == 200
        body = response.json()
        assert body["status"] == "success"
        assert body["text"] == "Extracted text from document."
        assert body["error"] is None

    def test_successful_png_extraction(self, client):
        with patch("app.api.ocr._get_ocr_service", return_value=self._mock_ocr_success()):
            response = client.post(
                "/api/v1/ocr/extract",
                files={"file": ("diagram.png", io.BytesIO(b"fake-png"), "image/png")},
            )

        assert response.status_code == 200
        assert response.json()["status"] == "success"

    def test_empty_document_returns_empty_status(self, client):
        with patch("app.api.ocr._get_ocr_service", return_value=self._mock_ocr_empty()):
            response = client.post(
                "/api/v1/ocr/extract",
                files={"file": ("blank.jpg", io.BytesIO(b"blank"), "image/jpeg")},
            )

        assert response.status_code == 200
        assert response.json()["status"] == "empty"
        assert response.json()["text"] is None

    def test_ocr_error_returns_error_status(self, client):
        with patch("app.api.ocr._get_ocr_service", return_value=self._mock_ocr_error()):
            response = client.post(
                "/api/v1/ocr/extract",
                files={"file": ("doc.jpg", io.BytesIO(b"bytes"), "image/jpeg")},
            )

        assert response.status_code == 200
        body = response.json()
        assert body["status"] == "error"
        assert body["error"] is not None

    def test_unsupported_file_type_returns_415(self, client):
        response = client.post(
            "/api/v1/ocr/extract",
            files={"file": ("spreadsheet.xlsx", io.BytesIO(b"data"), "application/vnd.ms-excel")},
        )
        assert response.status_code == 415

    def test_empty_file_returns_400(self, client):
        response = client.post(
            "/api/v1/ocr/extract",
            files={"file": ("empty.jpg", io.BytesIO(b""), "image/jpeg")},
        )
        assert response.status_code == 400

    def test_missing_file_returns_422(self, client):
        response = client.post("/api/v1/ocr/extract")
        assert response.status_code == 422

    def test_pdf_accepted(self, client):
        with patch("app.api.ocr._get_ocr_service", return_value=self._mock_ocr_success()):
            response = client.post(
                "/api/v1/ocr/extract",
                files={"file": ("scanned.pdf", io.BytesIO(b"%PDF-fake"), "application/pdf")},
            )

        assert response.status_code == 200


class TestOcrHealthEndpoint:
    """Tests for GET /api/v1/ocr/health."""

    def test_health_returns_200(self, client):
        response = client.get("/api/v1/ocr/health")
        assert response.status_code == 200

    def test_health_response_shape(self, client):
        response = client.get("/api/v1/ocr/health")
        body = response.json()
        assert "status" in body
        assert "provider" in body
        assert "credentials_configured" in body
        assert "message" in body

    def test_health_reports_unconfigured_when_no_credentials(self, client):
        with patch("app.api.ocr.is_credentials_configured", return_value=False):
            response = client.get("/api/v1/ocr/health")
        body = response.json()
        assert body["status"] == "unconfigured"
        assert body["credentials_configured"] is False

    def test_health_reports_ready_when_credentials_present(self, client):
        with patch("app.api.ocr.is_credentials_configured", return_value=True):
            response = client.get("/api/v1/ocr/health")
        body = response.json()
        assert body["status"] == "ready"
        assert body["credentials_configured"] is True
