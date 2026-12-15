"""Tests for the POST /api/v1/extract endpoint.

Fixtures are the same self-contained builders used by the dispatcher
suite (minimal PDF, in-memory DOCX, real PNG via Pillow, pymupdf
scanned/encrypted PDFs). Tesseract is fully MOCKED in the tests that
exercise the OCR path so the suite never depends on a local Tesseract
installation.
"""

from __future__ import annotations

import io

import docx
import pymupdf
import pytest
from fastapi.testclient import TestClient
from PIL import Image, ImageDraw

from app.core.config import settings
from app.ocr import tesseract_engine
from main import app

client = TestClient(app)

EXTRACT_URL = "/api/v1/extract"


# ---------------------------------------------------------------------------
# Fixture builders
# ---------------------------------------------------------------------------

def _pdf_bytes(text: str) -> bytes:
    """Assemble a minimal one-page PDF containing the given text."""
    content = f"BT /F1 12 Tf 72 720 Td ({text}) Tj ET".encode()
    objects = [
        b"<</Type/Catalog/Pages 2 0 R>>",
        b"<</Type/Pages/Kids[4 0 R]/Count 1>>",
        b"<</Type/Font/Subtype/Type1/BaseFont/Helvetica>>",
        (
            b"<</Type/Page/Parent 2 0 R/MediaBox[0 0 612 792]"
            b"/Contents 5 0 R/Resources<</Font<</F1 3 0 R>>>>>>"
        ),
        f"<</Length {len(content)}>>\nstream\n".encode() + content + b"\nendstream",
    ]
    out = io.BytesIO()
    out.write(b"%PDF-1.4\n")
    offsets: list[int] = []
    for number, body in enumerate(objects, start=1):
        offsets.append(out.tell())
        out.write(f"{number} 0 obj\n".encode() + body + b"\nendobj\n")
    xref_pos = out.tell()
    size = len(objects) + 1
    out.write(f"xref\n0 {size}\n".encode())
    out.write(b"0000000000 65535 f \n")
    for offset in offsets:
        out.write(f"{offset:010d} 00000 n \n".encode())
    out.write(
        f"trailer\n<</Size {size}/Root 1 0 R>>\n"
        f"startxref\n{xref_pos}\n%%EOF\n".encode()
    )
    return out.getvalue()


def _docx_bytes(text: str) -> bytes:
    document = docx.Document()
    document.add_paragraph(text)
    buffer = io.BytesIO()
    document.save(buffer)
    return buffer.getvalue()


def _png_bytes() -> bytes:
    image = Image.new("RGB", (160, 60), "white")
    draw = ImageDraw.Draw(image)
    draw.text((15, 15), "scanned note", fill="black")
    buffer = io.BytesIO()
    image.save(buffer, format="PNG")
    return buffer.getvalue()


def _scanned_pdf_bytes(page_count: int = 2) -> bytes:
    """A valid PDF with real pages but no text layer."""
    out = io.BytesIO()
    with pymupdf.open() as document:
        for _ in range(page_count):
            document.new_page()
        document.save(out)
    return out.getvalue()


def _encrypted_pdf_bytes() -> bytes:
    out = io.BytesIO()
    with pymupdf.open() as document:
        document.new_page()
        document.save(
            out,
            encryption=pymupdf.PDF_ENCRYPT_AES_256,
            owner_pw="owner-secret",
            user_pw="user-secret",
        )
    return out.getvalue()


def _mock_tesseract(monkeypatch, text: str = "  recognized   scan text "):
    monkeypatch.setattr(
        tesseract_engine.pytesseract,
        "get_tesseract_version",
        lambda: "5.4.0",
    )
    monkeypatch.setattr(
        tesseract_engine.pytesseract,
        "image_to_string",
        lambda image, lang=None, config=None: text,
    )


def _upload(name: str, data: bytes, content_type: str = "application/octet-stream"):
    return client.post(
        EXTRACT_URL, files={"file": (name, data, content_type)}
    )


# ---------------------------------------------------------------------------
# Success cases
# ---------------------------------------------------------------------------

def test_extract_pdf():
    response = _upload(
        "circular.pdf", _pdf_bytes("Extraction API circular for all departments.")
    )
    assert response.status_code == 200
    body = response.json()
    assert body["filename"] == "circular.pdf"
    assert body["format"] == "pdf"
    assert "Extraction API circular" in body["text"]
    assert body["character_count"] == len(body["text"])


def test_extract_docx():
    response = _upload(
        "notice.docx",
        _docx_bytes("Extraction API notice regarding the examination schedule."),
    )
    assert response.status_code == 200
    body = response.json()
    assert body["format"] == "docx"
    assert "Extraction API notice" in body["text"]


def test_extract_image_ocr(monkeypatch):
    _mock_tesseract(monkeypatch)
    for name in ("scan.png", "photo.jpg"):
        response = _upload(name, _png_bytes())
        assert response.status_code == 200
        body = response.json()
        assert body["format"] == "image"
        assert body["text"] == "recognized scan text"


def test_extract_scanned_pdf_ocr_fallback(monkeypatch):
    calls: list[int] = []

    def fake_image_to_string(image, lang=None, config=None):
        calls.append(1)
        return f"  scanned page {len(calls)} "

    monkeypatch.setattr(
        tesseract_engine.pytesseract, "get_tesseract_version", lambda: "5.4.0"
    )
    monkeypatch.setattr(
        tesseract_engine.pytesseract, "image_to_string", fake_image_to_string
    )

    response = _upload("lecture-notes.pdf", _scanned_pdf_bytes(page_count=2))

    assert response.status_code == 200
    body = response.json()
    assert body["format"] == "pdf"
    assert "scanned page 1" in body["text"]
    assert "scanned page 2" in body["text"]
    assert calls == [1, 1]  # one OCR call per page


# ---------------------------------------------------------------------------
# Error cases
# ---------------------------------------------------------------------------

def test_extract_missing_file_part():
    response = client.post(EXTRACT_URL, data={})
    assert response.status_code == 422
    assert "detail" in response.json()


def test_extract_unsupported_extension():
    response = _upload("notes.txt", b"plain text")
    assert response.status_code == 415
    assert "Unsupported file type" in response.json()["detail"]


def test_extract_doc_extension_gives_hint():
    response = _upload("old-letter.doc", b"\xd0\xcf\x11\xe0")
    assert response.status_code == 415
    assert "docx" in response.json()["detail"]


def test_extract_corrupt_pdf():
    response = _upload("broken.pdf", b"%PDF-1.4\nbroken")
    assert response.status_code == 422
    assert "not a valid PDF" in response.json()["detail"]


def test_extract_encrypted_pdf():
    response = _upload("secret.pdf", _encrypted_pdf_bytes())
    assert response.status_code == 422
    assert "encrypted" in response.json()["detail"]


def test_extract_pdf_name_with_docx_content():
    docx_data = _docx_bytes("mismatched content")
    response = _upload("report.pdf", docx_data)
    assert response.status_code == 422
    assert "not a PDF" in response.json()["detail"]


def test_extract_empty_file():
    response = _upload("empty.pdf", b"")
    assert response.status_code == 400
    assert "empty" in response.json()["detail"]


def test_extract_image_tesseract_unavailable(monkeypatch):
    def boom():
        raise RuntimeError("tesseract not found")

    monkeypatch.setattr(
        tesseract_engine.pytesseract, "get_tesseract_version", boom
    )
    response = _upload("scan.png", _png_bytes())
    assert response.status_code == 503
    assert "Tesseract" in response.json()["detail"]


def test_extract_oversized_upload(monkeypatch):
    # Shrink the limit instead of allocating a 50 MB payload.
    monkeypatch.setattr(settings, "max_upload_bytes", 100)
    response = _upload("big.pdf", _pdf_bytes("big document text"))
    assert response.status_code == 413
    assert "too large" in response.json()["detail"]


def test_extract_oversized_never_reaches_dispatcher(monkeypatch):
    from app.api import extraction as extraction_module

    def canary(*args, **kwargs):
        raise AssertionError("dispatcher must not be called for oversized uploads")

    monkeypatch.setattr(extraction_module, "extract_document_text", canary)
    monkeypatch.setattr(extraction_module, "detect_document_format", canary)
    monkeypatch.setattr(settings, "max_upload_bytes", 100)
    response = _upload("big.pdf", _pdf_bytes("big document text"))
    assert response.status_code == 413


# ---------------------------------------------------------------------------
# Regression: the categorize endpoint stays untouched
# ---------------------------------------------------------------------------

def test_categorize_endpoint_still_works():
    payload = {
        "text": (
            "This is to certify that the student is a bona fide student "
            "of this college pursuing the Bachelor of Engineering "
            "programme."
        )
    }
    response = client.post("/api/v1/categorize", json=payload)
    assert response.status_code == 200
    assert "predicted_category" in response.json()
