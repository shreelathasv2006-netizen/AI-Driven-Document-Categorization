"""Tests for app.document_processing.pdf_extractor (normal digital PDFs).

The fixtures are tiny valid PDFs assembled in-memory from raw PDF
objects, so no fixture files or extra libraries are needed. An
encrypted fixture is produced with pypdf's own writer.
"""

from __future__ import annotations

import io

import pytest
from pypdf import PdfReader, PdfWriter

from app.document_processing.pdf_extractor import (
    PdfExtractionError,
    extract_pdf_text,
    is_text_based_pdf,
)


# ---------------------------------------------------------------------------
# Minimal in-memory PDF builder
# ---------------------------------------------------------------------------

def _assemble_pdf(objects: list[bytes]) -> bytes:
    """Assemble raw PDF object bodies into a valid PDF with xref table."""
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


def _content_stream(text: str) -> bytes:
    content = f"BT /F1 12 Tf 72 720 Td ({text}) Tj ET".encode()
    return f"<</Length {len(content)}>>\nstream\n".encode() + content + b"\nendstream"


def _build_pdf(page_texts: list[str | None]) -> bytes:
    """Build a one-font PDF with one page per entry.

    A None entry produces a page with an empty content stream
    (a scanned-like, textless page).
    """
    n_pages = len(page_texts)
    kids = " ".join(f"{4 + 2 * i} 0 R" for i in range(n_pages))
    objects: list[bytes] = [
        b"<</Type/Catalog/Pages 2 0 R>>",
        f"<</Type/Pages/Kids[{kids}]/Count {n_pages}>>".encode(),
        b"<</Type/Font/Subtype/Type1/BaseFont/Helvetica>>",
    ]
    for i, text in enumerate(page_texts):
        page_number = 4 + 2 * i
        content_number = 5 + 2 * i
        objects.append(
            (
                f"<</Type/Page/Parent 2 0 R/MediaBox[0 0 612 792]"
                f"/Contents {content_number} 0 R"
                f"/Resources<</Font<</F1 3 0 R>>>>>>"
            ).encode()
        )
        objects.append(
            _content_stream(text) if text is not None
            else b"<</Length 0>>\nstream\n\nendstream"
        )
    return _assemble_pdf(objects)


def _encrypt(source: bytes, password: str = "secret") -> bytes:
    """Return an encrypted copy of a PDF using pypdf's writer."""
    reader = PdfReader(io.BytesIO(source))
    writer = PdfWriter()
    for page in reader.pages:
        writer.add_page(page)
    writer.encrypt(password)
    buffer = io.BytesIO()
    writer.write(buffer)
    return buffer.getvalue()


SINGLE_PAGE_PDF = _build_pdf(["Hello, this is a college circular document."])
MULTI_PAGE_PDF = _build_pdf(
    [
        "First page: notice of the annual day celebration.",
        "Second page: schedule of events and instructions.",
        "Third page: contact details of the coordinators.",
    ]
)
TEXTLESS_PDF = _build_pdf([None])
WHITESPACE_PDF = _build_pdf(["Hello     World\n\n\n   from   the    college"])
SHORT_TEXT_PDF = _build_pdf(["Notice."])
ENCRYPTED_PDF = _encrypt(SINGLE_PAGE_PDF)
CORRUPT_BYTES = b"this is definitely not a pdf file"
TRUNCATED_PDF = SINGLE_PAGE_PDF[: len(SINGLE_PAGE_PDF) // 2]


# ---------------------------------------------------------------------------
# extract_pdf_text
# ---------------------------------------------------------------------------

def test_single_page_extraction_from_bytes():
    text = extract_pdf_text(SINGLE_PAGE_PDF)
    assert "college circular" in text


def test_single_page_extraction_from_path(tmp_path):
    path = tmp_path / "document.pdf"
    path.write_bytes(SINGLE_PAGE_PDF)
    text = extract_pdf_text(path)
    assert "college circular" in text


def test_multi_page_extraction_contains_all_pages():
    text = extract_pdf_text(MULTI_PAGE_PDF)
    assert "First page" in text
    assert "Second page" in text
    assert "Third page" in text
    # pages are separated by a blank line
    assert "\n\n" in text


def test_whitespace_is_normalized():
    text = extract_pdf_text(WHITESPACE_PDF)
    assert "  " not in text
    assert "\n\n" not in text
    assert "Hello World from the college" in text


def test_short_valid_document_is_accepted():
    # No fixed minimum length: a one-line document must extract fine.
    text = extract_pdf_text(SHORT_TEXT_PDF)
    assert text == "Notice."


def test_missing_file_raises_clear_error(tmp_path):
    with pytest.raises(PdfExtractionError, match="not found"):
        extract_pdf_text(tmp_path / "missing.pdf")


def test_empty_bytes_raises_clear_error():
    with pytest.raises(PdfExtractionError, match="empty"):
        extract_pdf_text(b"")


def test_empty_file_raises_clear_error(tmp_path):
    path = tmp_path / "empty.pdf"
    path.write_bytes(b"")
    with pytest.raises(PdfExtractionError, match="empty"):
        extract_pdf_text(path)


def test_invalid_bytes_raise_clear_error():
    with pytest.raises(PdfExtractionError, match="not a valid PDF|corrupt|could not be opened"):
        extract_pdf_text(CORRUPT_BYTES)


def test_truncated_pdf_raises_clear_error():
    with pytest.raises(PdfExtractionError):
        extract_pdf_text(TRUNCATED_PDF)


def test_encrypted_pdf_raises_clear_error():
    with pytest.raises(PdfExtractionError, match="encrypted|password"):
        extract_pdf_text(ENCRYPTED_PDF)


def test_textless_pdf_raises_clear_error_mentioning_ocr():
    with pytest.raises(PdfExtractionError, match="no extractable text"):
        extract_pdf_text(TEXTLESS_PDF)


# ---------------------------------------------------------------------------
# is_text_based_pdf
# ---------------------------------------------------------------------------

def test_text_pdf_is_detected_as_text_based():
    assert is_text_based_pdf(SINGLE_PAGE_PDF) is True


def test_short_text_pdf_is_detected_as_text_based():
    # Regression guard: no minimum-length cutoff for valid short docs.
    assert is_text_based_pdf(SHORT_TEXT_PDF) is True


def test_textless_pdf_is_not_text_based():
    assert is_text_based_pdf(TEXTLESS_PDF) is False


def test_corrupt_pdf_is_not_text_based():
    assert is_text_based_pdf(CORRUPT_BYTES) is False


def test_missing_file_is_not_text_based(tmp_path):
    assert is_text_based_pdf(tmp_path / "missing.pdf") is False


def test_empty_bytes_are_not_text_based():
    assert is_text_based_pdf(b"") is False
