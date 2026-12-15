"""Tests for app.document_processing.dispatcher.

Fixtures are minimal valid PDF/DOCX documents built in-memory (same
technique as the extractor test suites), so the tests are fully
self-contained.
"""

from __future__ import annotations

import io

import docx
import pymupdf
import pytest
from PIL import Image, ImageDraw, ImageFont

from app.document_processing.dispatcher import (
    DocumentProcessingError,
    detect_document_format,
    extract_document_text,
)
from app.document_processing.docx_extractor import extract_docx_text
from app.document_processing.pdf_extractor import extract_pdf_text
from app.ocr import tesseract_engine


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


PDF = _pdf_bytes("Dispatcher test circular for all departments.")
DOCX = _docx_bytes("Dispatcher test notice regarding the examination schedule.")


# ---------------------------------------------------------------------------
# detect_document_format
# ---------------------------------------------------------------------------

def test_detect_pdf():
    assert detect_document_format("report.pdf", PDF) == "pdf"


def test_detect_docx():
    assert detect_document_format("notice.docx", DOCX) == "docx"


def test_detect_image_formats():
    assert detect_document_format("scan.png", b"\x89PNG") == "image"
    assert detect_document_format("photo.jpg", b"\xff\xd8") == "image"
    assert detect_document_format("capture.JPEG", b"\xff\xd8") == "image"


def test_detect_is_case_insensitive():
    assert detect_document_format("REPORT.PDF", PDF) == "pdf"
    assert detect_document_format("NOTICE.Docx", DOCX) == "docx"


def test_detect_rejects_unsupported_extension():
    with pytest.raises(DocumentProcessingError, match="Unsupported file type"):
        detect_document_format("notes.txt", b"plain text")


def test_detect_rejects_magic_mismatch():
    with pytest.raises(DocumentProcessingError, match="not a PDF"):
        detect_document_format("report.pdf", DOCX)
    with pytest.raises(DocumentProcessingError, match="not a DOCX"):
        detect_document_format("notice.docx", PDF)


# ---------------------------------------------------------------------------
# extract_document_text
# ---------------------------------------------------------------------------

def test_pdf_routing_extracts_text():
    text = extract_document_text(PDF, "report.pdf")
    assert "Dispatcher test circular" in text
    # identical to calling the extractor directly (no re-processing)
    assert text == extract_pdf_text(PDF)


def test_docx_routing_extracts_text():
    text = extract_document_text(DOCX, "notice.docx")
    assert "Dispatcher test notice" in text
    assert text == extract_docx_text(DOCX)


def test_extensions_are_case_insensitive():
    assert "Dispatcher test circular" in extract_document_text(PDF, "REPORT.PDF")
    assert "Dispatcher test notice" in extract_document_text(DOCX, "notice.DOCX")


def test_empty_bytes_rejected():
    with pytest.raises(DocumentProcessingError, match="empty"):
        extract_document_text(b"", "report.pdf")


def test_empty_filename_rejected():
    with pytest.raises(DocumentProcessingError, match="Filename is empty"):
        extract_document_text(PDF, "   ")


def test_no_extension_rejected():
    with pytest.raises(DocumentProcessingError, match="Unsupported file type"):
        extract_document_text(PDF, "report")


def test_txt_rejected_with_general_message():
    with pytest.raises(
        DocumentProcessingError,
        match=r"\.pdf, \.docx, \.png, \.jpg and \.jpeg",
    ):
        extract_document_text(b"hello", "notes.txt")


def test_doc_rejected_with_save_as_docx_hint():
    with pytest.raises(DocumentProcessingError, match=r"save.*as.*\.docx|\.docx"):
        extract_document_text(b"\xd0\xcf\x11\xe0", "old-letter.doc")


def test_unsupported_image_format_rejected():
    for name in ("animation.gif", "vector.svg", "bitmap.bmp"):
        with pytest.raises(DocumentProcessingError, match="Unsupported file type"):
            extract_document_text(b"whatever", name)


def test_pdf_name_with_docx_content_rejected():
    with pytest.raises(DocumentProcessingError, match="not a PDF"):
        extract_document_text(DOCX, "report.pdf")


def test_docx_name_with_pdf_content_rejected():
    with pytest.raises(DocumentProcessingError, match="not a DOCX"):
        extract_document_text(PDF, "notice.docx")


def test_corrupt_pdf_content_keeps_extractor_error():
    # Valid %PDF magic but unparseable body: the underlying
    # PdfExtractionError message must be preserved.
    with pytest.raises(DocumentProcessingError, match="not a valid PDF|corrupt|parse"):
        extract_document_text(b"%PDF-1.4\nbroken", "broken.pdf")


def test_textless_docx_keeps_extractor_error():
    document = docx.Document()  # no content at all
    buffer = io.BytesIO()
    document.save(buffer)
    with pytest.raises(DocumentProcessingError, match="no extractable text"):
        extract_document_text(buffer.getvalue(), "empty.docx")


# ---------------------------------------------------------------------------
# OCR routing (Tesseract fully MOCKED, so no local install is needed)
# ---------------------------------------------------------------------------

def _real_png_bytes() -> bytes:
    """A small real PNG so Pillow accepts it inside the OCR engine."""
    image = Image.new("RGB", (120, 40), "white")
    draw = ImageDraw.Draw(image)
    draw.text((10, 10), "scan", fill="black")
    buffer = io.BytesIO()
    image.save(buffer, format="PNG")
    return buffer.getvalue()


def _real_jpg_bytes() -> bytes:
    image = Image.new("RGB", (120, 40), "white")
    buffer = io.BytesIO()
    image.save(buffer, format="JPEG")
    return buffer.getvalue()


def _scanned_pdf_bytes(page_count: int = 2) -> bytes:
    """A valid PDF with real pages but no text layer (scanned-like)."""
    out = io.BytesIO()
    with pymupdf.open() as document:
        for _ in range(page_count):
            document.new_page()
        document.save(out)
    return out.getvalue()


def _encrypted_pdf_bytes() -> bytes:
    """A valid but password-protected PDF."""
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
    """Mock the Tesseract binary interaction on the OCR engine module."""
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


def _forbid_tesseract(monkeypatch):
    """Make any Tesseract call fail the test (proves OCR never runs)."""

    def canary(*args, **kwargs):  # pragma: no cover - must not happen
        raise AssertionError("OCR engine must not be invoked for this input")

    monkeypatch.setattr(
        tesseract_engine.pytesseract, "image_to_string", canary
    )


def test_image_formats_route_to_mocked_ocr(monkeypatch):
    _mock_tesseract(monkeypatch)
    png = _real_png_bytes()
    jpg = _real_jpg_bytes()
    for name, data in (
        ("scan.png", png),
        ("photo.jpg", jpg),
        ("capture.jpeg", jpg),
        ("mixed-case.PNG", png),
    ):
        text = extract_document_text(data, name)
        assert text == "recognized scan text"


def test_image_ocr_failure_is_wrapped(monkeypatch):
    _mock_tesseract(monkeypatch, text="   ")  # blank OCR result
    with pytest.raises(DocumentProcessingError, match="could not recognize"):
        extract_document_text(_real_png_bytes(), "scan.png")


def test_image_with_tesseract_missing_clear_error(monkeypatch):
    def boom():
        raise RuntimeError("tesseract not found")

    monkeypatch.setattr(
        tesseract_engine.pytesseract, "get_tesseract_version", boom
    )
    with pytest.raises(DocumentProcessingError, match="Tesseract"):
        extract_document_text(_real_png_bytes(), "scan.png")


def test_image_bytes_not_a_valid_image(monkeypatch):
    _mock_tesseract(monkeypatch)
    with pytest.raises(DocumentProcessingError, match="not a valid image"):
        extract_document_text(b"not an image at all", "fake.png")


def test_scanned_pdf_falls_back_to_ocr(monkeypatch):
    scanned = _scanned_pdf_bytes(page_count=2)
    calls: list[object] = []

    def fake_image_to_string(image, lang=None, config=None):
        calls.append(1)
        return f"  scanned page {len(calls)} "

    monkeypatch.setattr(
        tesseract_engine.pytesseract, "get_tesseract_version", lambda: "5.4.0"
    )
    monkeypatch.setattr(
        tesseract_engine.pytesseract, "image_to_string", fake_image_to_string
    )

    text = extract_document_text(scanned, "lecture-notes.pdf")

    assert "scanned page 1" in text
    assert "scanned page 2" in text
    assert calls == [1, 1]  # exactly one OCR call per page


def test_corrupt_pdf_never_reaches_ocr(monkeypatch):
    _forbid_tesseract(monkeypatch)
    with pytest.raises(
        DocumentProcessingError, match="not a valid PDF|corrupt"
    ):
        extract_document_text(b"%PDF-1.4\nbroken", "broken.pdf")


def test_encrypted_pdf_never_reaches_ocr(monkeypatch):
    _forbid_tesseract(monkeypatch)
    with pytest.raises(DocumentProcessingError, match="encrypted"):
        extract_document_text(_encrypted_pdf_bytes(), "secret.pdf")
