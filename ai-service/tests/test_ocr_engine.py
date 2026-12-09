"""Tests for app.ocr.tesseract_engine (and the PyMuPDF rasterizer).

All Tesseract interactions are MOCKED so the suite passes on machines
without Tesseract installed. The only real dependency exercised is
PyMuPDF rendering (a pure pip wheel) and Pillow image parsing.
"""

from __future__ import annotations

import io

import pymupdf
import pytest
from PIL import Image, ImageDraw, ImageFont

from app.ocr import tesseract_engine
from app.ocr.pdf_rasterizer import RasterizationError, render_pdf_pages
from app.ocr.tesseract_engine import (
    OcrError,
    is_tesseract_available,
    ocr_image,
    ocr_pdf,
)


# ---------------------------------------------------------------------------
# Fixture builders (real images/PDFs, mocked OCR)
# ---------------------------------------------------------------------------

def _png_bytes() -> bytes:
    """A real small PNG image."""
    image = Image.new("RGB", (120, 40), "white")
    draw = ImageDraw.Draw(image)
    try:
        font = ImageFont.load_default()
    except Exception:  # pragma: no cover - fallback for odd Pillow builds
        font = None
    draw.text((10, 10), "hello", fill="black", font=font)
    buffer = io.BytesIO()
    image.save(buffer, format="PNG")
    return buffer.getvalue()


def _jpg_bytes() -> bytes:
    """A real small JPEG image."""
    image = Image.new("RGB", (120, 40), "white")
    buffer = io.BytesIO()
    image.save(buffer, format="JPEG")
    return buffer.getvalue()


def _textless_pdf(page_count: int = 1) -> bytes:
    """A valid PDF with pages but no text layer (scanned-like)."""
    out = io.BytesIO()
    with pymupdf.open() as doc:
        for _ in range(page_count):
            doc.new_page()
        doc.tobytes()
        doc.save(out)
    return out.getvalue()


# ---------------------------------------------------------------------------
# Tesseract availability (mocked)
# ---------------------------------------------------------------------------

def test_availability_probe_true_when_version_ok(monkeypatch):
    monkeypatch.setattr(
        tesseract_engine.pytesseract, "get_tesseract_version", lambda: "5.4.0"
    )
    assert is_tesseract_available() is True


def test_availability_probe_false_when_missing(monkeypatch):
    def boom():
        raise RuntimeError("tesseract not found")

    monkeypatch.setattr(
        tesseract_engine.pytesseract, "get_tesseract_version", boom
    )
    assert is_tesseract_available() is False


def test_ocr_image_raises_clear_error_when_tesseract_missing(monkeypatch):
    def boom():
        raise RuntimeError("tesseract not found")

    monkeypatch.setattr(
        tesseract_engine.pytesseract, "get_tesseract_version", boom
    )
    with pytest.raises(OcrError, match="Tesseract program was not found"):
        ocr_image(_png_bytes())


# ---------------------------------------------------------------------------
# ocr_image (engine mocked)
# ---------------------------------------------------------------------------

@pytest.fixture()
def mock_engine(monkeypatch):
    """Replace the Tesseract call and the availability probe."""
    calls: list[object] = []

    def fake_image_to_string(image, lang=None, config=None):
        calls.append(lang)
        return "  OCR   text from image "

    monkeypatch.setattr(
        tesseract_engine.pytesseract,
        "image_to_string",
        fake_image_to_string,
    )
    monkeypatch.setattr(
        tesseract_engine.pytesseract,
        "get_tesseract_version",
        lambda: "5.4.0",
    )
    return calls


def test_ocr_image_png_returns_normalized_text(mock_engine):
    text = ocr_image(_png_bytes())
    assert text == "OCR text from image"


def test_ocr_image_jpeg_routes_the_same_way(mock_engine):
    assert ocr_image(_jpg_bytes()) == "OCR text from image"


def test_ocr_image_passes_configured_language(mock_engine):
    ocr_image(_png_bytes(), language="kan")
    assert mock_engine == ["kan"]
    ocr_image(_png_bytes())  # default from settings
    assert mock_engine[-1] == "kan" or mock_engine[-1] == "eng"


def test_ocr_image_rejects_non_image_bytes(mock_engine):
    with pytest.raises(OcrError, match="not a valid image"):
        ocr_image(b"definitely not an image")


def test_ocr_image_blank_result_raises_clear_error(mock_engine, monkeypatch):
    monkeypatch.setattr(
        tesseract_engine.pytesseract,
        "image_to_string",
        lambda image, lang=None, config=None: "   ",
    )
    with pytest.raises(OcrError, match="could not recognize any text"):
        ocr_image(_png_bytes())


# ---------------------------------------------------------------------------
# Rasterizer (real PyMuPDF, no OCR involved)
# ---------------------------------------------------------------------------

def test_render_pdf_pages_returns_png_per_page():
    pages = render_pdf_pages(_textless_pdf(2), dpi=72)
    assert len(pages) == 2
    for page in pages:
        assert page.startswith(b"\x89PNG")


def test_render_pdf_pages_rejects_invalid_bytes():
    with pytest.raises(RasterizationError, match="could not be opened as a PDF"):
        render_pdf_pages(b"not a pdf at all")


def test_render_pdf_pages_rejects_empty_bytes():
    with pytest.raises(RasterizationError, match="empty"):
        render_pdf_pages(b"")


# ---------------------------------------------------------------------------
# ocr_pdf (rasterization real, engine mocked)
# ---------------------------------------------------------------------------

def test_ocr_pdf_joins_page_texts(mock_engine, monkeypatch):
    calls: list[int] = []

    def fake(image, lang=None, config=None):
        calls.append(1)
        return f"  page text {len(calls)}  "

    monkeypatch.setattr(tesseract_engine.pytesseract, "image_to_string", fake)

    text = ocr_pdf(_textless_pdf(3), dpi=72)

    assert "page text 1" in text
    assert "page text 2" in text
    assert "page text 3" in text
    assert text.count("\n\n") == 2  # three pages, blank-line separated


def test_ocr_pdf_invalid_pdf_raises_rasterization_error(mock_engine):
    # Invalid bytes are reported as a rasterization failure (not an
    # engine failure) so callers can distinguish a bad document.
    with pytest.raises(RasterizationError, match="could not be opened as a PDF"):
        ocr_pdf(b"garbage bytes")


def test_ocr_pdf_blank_pages_raise_clear_error(mock_engine, monkeypatch):
    monkeypatch.setattr(
        tesseract_engine.pytesseract,
        "image_to_string",
        lambda image, lang=None, config=None: "",
    )
    with pytest.raises(OcrError, match="could not recognize any text"):
        ocr_pdf(_textless_pdf(1), dpi=72)


# ---------------------------------------------------------------------------
# Optional live-Tesseract sanity check
# ---------------------------------------------------------------------------

def test_live_tesseract_ocr_sanity():
    """
    End-to-end sanity check with a REAL Tesseract binary.

    Skips automatically when Tesseract is not installed or not
    reachable, so the suite stays green on machines without it.
    """
    if not is_tesseract_available():
        pytest.skip("Tesseract is not installed or not reachable on this machine")

    image = Image.new("RGB", (420, 130), "white")
    draw = ImageDraw.Draw(image)
    try:
        font = ImageFont.load_default(size=64)
    except TypeError:  # older Pillow without sized default font
        font = ImageFont.load_default()
    draw.text((20, 25), "HELLO OCR", fill="black", font=font)
    buffer = io.BytesIO()
    image.save(buffer, format="PNG")

    text = ocr_image(buffer.getvalue())

    assert text, "live Tesseract returned no text for a clear test image"
    assert "HELLO" in text.upper() or "OCR" in text.upper()
