"""
DOCX text extraction for Word (.docx) documents.

This module implements the DOCX step of the document-processing plan
for the AI-Driven Document Categorization and Retrieval System. It
extracts paragraph and table text in original document order using the
python-docx library.

Scope (deliberately limited):
    - modern .docx files only (OOXML package)
    - legacy binary .doc files are rejected with a clear error
    - NO OCR (later step)
    - no REST endpoint (later step)

Public API:
    extract_docx_text(source)  -> str
    is_valid_docx(source)      -> bool
"""

from __future__ import annotations

import io
import logging
import re
import zipfile
from pathlib import Path

import docx
from docx.document import Document as _DocumentObject
from docx.table import Table
from docx.text.paragraph import Paragraph

logger = logging.getLogger(__name__)

# Whitespace runs collapsed to a single space, mirroring the PDF module.
_WHITESPACE_RUN = re.compile(r"\s+")

# Legacy Word 97-2003 (OLE2 compound document) magic bytes.
_OLE2_MAGIC = b"\xd0\xcf\x11\xe0"


class DocxExtractionError(ValueError):
    """Raised when text cannot be extracted from a DOCX file, with a
    clear, user-facing reason attached."""


def _as_bytes(source: str | Path | bytes | bytearray) -> bytes:
    """Load the DOCX bytes from a path or pass through raw bytes."""
    if isinstance(source, (bytes, bytearray)):
        data = bytes(source)
        if not data:
            raise DocxExtractionError(
                "DOCX input is empty (0 bytes). Provide a valid .docx file."
            )
        return data

    path = Path(source)
    if not path.is_file():
        raise DocxExtractionError(f"DOCX file not found: {path}")

    if path.stat().st_size == 0:
        raise DocxExtractionError(f"DOCX file is empty (0 bytes): {path}")

    try:
        data = path.read_bytes()
    except OSError as exc:
        raise DocxExtractionError(
            f"DOCX file could not be read: {path} ({exc})"
        ) from exc

    return data


def _open_document(data: bytes) -> _DocumentObject:
    """Open the DOCX package with python-docx, with clear error checks."""
    if data.startswith(_OLE2_MAGIC):
        raise DocxExtractionError(
            "The file is a legacy Word 97-2003 '.doc' document. "
            "Only modern '.docx' files are supported; please save the "
            "document as .docx and upload again."
        )

    if not data.startswith(b"PK"):
        raise DocxExtractionError(
            "The file is not a valid DOCX. Expected a Word .docx "
            "document (a ZIP-based Office Open XML package)."
        )

    try:
        document = docx.Document(io.BytesIO(data))
    except zipfile.BadZipFile as exc:
        raise DocxExtractionError(
            "The file looks like a ZIP container but is not a valid "
            f"DOCX package (corrupt or incomplete): {exc}"
        ) from exc
    except Exception as exc:  # defensive: unexpected parser failures
        raise DocxExtractionError(
            f"The DOCX could not be opened ({exc})."
        ) from exc

    return document


def _normalize_text(text: str) -> str:
    """Collapse whitespace runs to single spaces and trim the ends."""
    return _WHITESPACE_RUN.sub(" ", text).strip()


def _iter_blocks(document: _DocumentObject):
    """
    Yield paragraphs and tables in original document order.

    python-docx exposes document.paragraphs and document.tables as
    separate lists, which loses the real order. Walking the underlying
    body element preserves the sequence in which blocks appear in the
    file (e.g. paragraph, table, paragraph).
    """
    body = document.element.body
    for child in body.iterchildren():
        if child.tag.endswith("}p"):
            yield Paragraph(child, document)
        elif child.tag.endswith("}tbl"):
            yield Table(child, document)


def _table_text(table: Table) -> str:
    """Render a table as one line per row, cells joined with spaces."""
    lines: list[str] = []
    for row in table.rows:
        cells = [_normalize_text(cell.text) for cell in row.cells]
        line = " ".join(c for c in cells if c)
        if line:
            lines.append(line)
    return "\n".join(lines)


def _extract_blocks(document: _DocumentObject) -> list[str]:
    """Extract the normalized text of every paragraph and table."""
    blocks: list[str] = []
    for block in _iter_blocks(document):
        if isinstance(block, Paragraph):
            text = _normalize_text(block.text)
            if text:
                blocks.append(text)
        else:  # Table
            text = _table_text(block)
            if text:
                blocks.append(text)
    return blocks


def is_valid_docx(source: str | Path | bytes | bytearray) -> bool:
    """
    Check whether the source is a readable .docx with meaningful text.

    A document is considered valid when it parses as a DOCX package
    and yields at least one non-whitespace character of paragraph or
    table text. There is deliberately NO fixed minimum length, so short
    but valid documents (a one-line notice) are never rejected.

    Returns:
        True  - parseable DOCX with extractable text
        False - invalid, corrupt, legacy .doc, missing, empty, or
                text-less input
    """
    try:
        data = _as_bytes(source)
        document = _open_document(data)
        return any(b != "" for b in _extract_blocks(document))
    except DocxExtractionError:
        return False


def extract_docx_text(source: str | Path | bytes | bytearray) -> str:
    """
    Extract the text of a Word .docx document.

    Args:
        source: a filesystem path (str or Path) to the file, or the raw
            DOCX bytes.

    Returns:
        The cleaned text of the document. Paragraphs and table rows are
        normalized (whitespace collapsed) and joined with newlines,
        preserving the original order of blocks.

    Raises:
        DocxExtractionError: with a clear reason if the file is missing,
            empty, invalid/corrupt, a legacy .doc, or contains no
            extractable text.
    """
    data = _as_bytes(source)
    document = _open_document(data)
    blocks = _extract_blocks(document)

    if not blocks:
        raise DocxExtractionError(
            "The DOCX has no extractable text. The document appears to "
            "be empty or contains only non-text content (e.g. images)."
        )

    text = "\n".join(blocks)

    logger.info(
        "Extracted text from DOCX (%d block(s), %d characters)",
        len(blocks),
        len(text),
    )
    return text
