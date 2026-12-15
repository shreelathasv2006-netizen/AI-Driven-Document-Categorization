"""
PDF text extraction for normal, text-based (digital) PDF documents.

This module implements Step 1 of the document-processing plan for the
AI-Driven Document Categorization and Retrieval System. It extracts the
embedded text layer of a PDF using the pypdf library.

Scope (deliberately limited):
    - normal digital PDFs only (text layer present)
    - NO OCR (scanned PDFs are rejected with a clear error; OCR is a
      later step)
    - NO DOCX extraction (later step)
    - no REST endpoint (later step)

Public API:
    extract_pdf_text(source)   -> str
    is_text_based_pdf(source)  -> bool
"""

from __future__ import annotations

import io
import logging
import re
from pathlib import Path

from pypdf import PdfReader
from pypdf.errors import PdfReadError

logger = logging.getLogger(__name__)

# Whitespace runs (spaces, tabs, newlines, form feeds, unicode spaces)
# collapsed to a single space so the classifier sees clean text.
_WHITESPACE_RUN = re.compile(r"\s+")


class PdfExtractionError(ValueError):
    """Raised when text cannot be extracted from a PDF, with a clear,
    user-facing reason attached."""


def _as_bytes(source: str | Path | bytes | bytearray) -> bytes:
    """Load the PDF bytes from a path or pass through raw bytes."""
    if isinstance(source, (bytes, bytearray)):
        data = bytes(source)
        if not data:
            raise PdfExtractionError(
                "PDF input is empty (0 bytes). Provide a valid PDF file."
            )
        return data

    path = Path(source)
    if not path.is_file():
        raise PdfExtractionError(f"PDF file not found: {path}")

    size = path.stat().st_size
    if size == 0:
        raise PdfExtractionError(f"PDF file is empty (0 bytes): {path}")

    try:
        data = path.read_bytes()
    except OSError as exc:
        raise PdfExtractionError(
            f"PDF file could not be read: {path} ({exc})"
        ) from exc

    return data


def _open_reader(data: bytes) -> PdfReader:
    """Open the PDF with pypdf and apply the shared validity checks."""
    try:
        reader = PdfReader(io.BytesIO(data))
    except PdfReadError as exc:
        raise PdfExtractionError(
            "The file is not a valid PDF or is corrupt "
            f"(pypdf could not parse it: {exc})."
        ) from exc
    except Exception as exc:  # defensive: unexpected parser failures
        raise PdfExtractionError(
            f"The PDF could not be opened ({exc})."
        ) from exc

    if reader.is_encrypted:
        raise PdfExtractionError(
            "The PDF is password-protected/encrypted. "
            "Encrypted PDFs are not supported."
        )

    if len(reader.pages) == 0:
        raise PdfExtractionError(
            "The PDF contains no pages."
        )
    return reader


def _normalize_text(text: str) -> str:
    """Collapse whitespace runs to single spaces and trim the ends."""
    return _WHITESPACE_RUN.sub(" ", text).strip()


def _extract_pages(reader: PdfReader) -> list[str]:
    """Extract and normalize the text of every page."""
    pages: list[str] = []
    for index, page in enumerate(reader.pages):
        try:
            raw = page.extract_text() or ""
        except Exception as exc:  # a single bad page should not pass silently
            logger.warning("Text extraction failed on page %d: %s", index + 1, exc)
            raw = ""
        pages.append(_normalize_text(raw))
    return pages


def _join_pages(pages: list[str]) -> str:
    """Join per-page text; empty pages are skipped."""
    return "\n\n".join(p for p in pages if p)


def is_text_based_pdf(source: str | Path | bytes | bytearray) -> bool:
    """
    Check whether the PDF has a meaningful embedded text layer.

    A PDF is considered text-based when at least one page yields at
    least one non-whitespace character of extractable text. There is
    deliberately NO fixed minimum length, so short but valid documents
    (a one-line certificate, a small notice) are never rejected.

    Returns:
        True  - extractable text exists (normal digital PDF)
        False - no text layer (likely a scanned/image PDF) or the file
                could not be parsed at all
    """
    try:
        data = _as_bytes(source)
        reader = _open_reader(data)
        return any(p != "" for p in _extract_pages(reader))
    except PdfExtractionError:
        return False


def extract_pdf_text(source: str | Path | bytes | bytearray) -> str:
    """
    Extract the embedded text of a normal (text-based) PDF.

    Args:
        source: a filesystem path (str or Path) to the PDF, or the raw
            PDF bytes.

    Returns:
        The cleaned text of the document. Pages are joined with a
        blank line; excess whitespace is collapsed.

    Raises:
        PdfExtractionError: with a clear reason if the file is missing,
            empty, invalid/corrupt, encrypted, page-less, or has no
            extractable text (scanned document - OCR is a later step).
    """
    data = _as_bytes(source)
    reader = _open_reader(data)
    pages = _extract_pages(reader)
    text = _join_pages(pages)

    if not text:
        raise PdfExtractionError(
            "The PDF has no extractable text. It is likely a scanned "
            "or image-only document; OCR support is not implemented yet."
        )

    logger.info(
        "Extracted text from %d page(s) (%d characters)",
        len(reader.pages),
        len(text),
    )
    return text
