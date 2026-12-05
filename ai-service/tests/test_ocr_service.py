"""
Unit tests for OcrService.

All tests use mock Vision API clients — no real Google credentials required.
"""

import pytest
from app.ocr.ocr_service import OcrService, OcrResult


class TestOcrServiceImage:
    """Tests for image (JPEG / PNG) OCR extraction."""

    def test_extracts_text_from_jpeg(self, mock_vision_client):
        service = OcrService(vision_client=mock_vision_client)
        result  = service.extract_text(b"fake-jpeg-bytes", "image/jpeg", "photo.jpg")

        assert result.status == "success"
        assert result.text is not None
        assert "Mock OCR" in result.text
        assert result.error is None

    def test_extracts_text_from_png(self, mock_vision_client):
        service = OcrService(vision_client=mock_vision_client)
        result  = service.extract_text(b"fake-png-bytes", "image/png", "scan.png")

        assert result.status == "success"
        assert result.text is not None

    def test_returns_empty_when_no_text_detected(self, mock_vision_client_empty):
        service = OcrService(vision_client=mock_vision_client_empty)
        result  = service.extract_text(b"blank-image-bytes", "image/jpeg", "blank.jpg")

        assert result.status == "empty"
        assert result.text is None
        assert result.error is None

    def test_returns_error_on_vision_api_error(self, mock_vision_client_error):
        service = OcrService(vision_client=mock_vision_client_error)
        result  = service.extract_text(b"some-bytes", "image/jpeg", "image.jpg")

        assert result.status == "error"
        assert result.text is None
        assert "PERMISSION_DENIED" in result.error

    def test_returns_error_for_empty_bytes(self, mock_vision_client):
        service = OcrService(vision_client=mock_vision_client)
        result  = service.extract_text(b"", "image/jpeg", "empty.jpg")

        assert result.status == "error"
        assert result.error is not None

    def test_returns_error_when_client_is_none(self):
        """When no client can be initialised, extraction must fail gracefully."""
        service = OcrService(vision_client=None)
        # Patch the internal method so it doesn't try to load real credentials
        import unittest.mock as mock_module
        with mock_module.patch(
            "app.ocr.ocr_service.OcrService._get_client", return_value=None
        ):
            result = service.extract_text(b"bytes", "image/jpeg", "test.jpg")
        assert result.status == "error"
        assert "could not be initialised" in result.error

    def test_rejects_oversized_file(self, mock_vision_client):
        from app.ocr.ocr_service import MAX_FILE_SIZE_BYTES
        service  = OcrService(vision_client=mock_vision_client)
        big_data = b"x" * (MAX_FILE_SIZE_BYTES + 1)
        result   = service.extract_text(big_data, "image/jpeg", "big.jpg")

        assert result.status == "error"
        assert "exceeds maximum" in result.error


class TestOcrServiceConfig:
    """Tests for language hint and configuration handling."""

    def test_uses_configured_language_hint(self, mock_vision_client):
        service = OcrService(vision_client=mock_vision_client, language_hint="hi")
        service.extract_text(b"bytes", "image/jpeg", "hindi_doc.jpg")

        assert mock_vision_client.document_text_detection.called, \
            "document_text_detection should have been called"

        call_kwargs = mock_vision_client.document_text_detection.call_args
        # The image_context is passed as a keyword argument
        if call_kwargs.kwargs:
            image_context = call_kwargs.kwargs.get("image_context")
        else:
            # Positional args fallback
            image_context = call_kwargs[1].get("image_context") if len(call_kwargs) > 1 else None

        assert image_context is not None, "image_context must be passed to Vision API call"
        assert "hi" in image_context.language_hints
