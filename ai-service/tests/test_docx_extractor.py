"""Tests for app.document_processing.docx_extractor.

All fixtures are built in-memory (or as temp files) using python-docx
itself as the writer, plus raw-byte cases for invalid inputs. No
external fixture files are needed.
"""

from __future__ import annotations

import io
import zipfile

import docx
import pytest

from app.document_processing.docx_extractor import (
    DocxExtractionError,
    extract_docx_text,
    is_valid_docx,
)


# ---------------------------------------------------------------------------
# Fixture builders
# ---------------------------------------------------------------------------

def _docx_bytes(paragraphs: list[str]) -> bytes:
    """A minimal DOCX with the given paragraph texts."""
    document = docx.Document()
    for text in paragraphs:
        document.add_paragraph(text)
    buffer = io.BytesIO()
    document.save(buffer)
    return buffer.getvalue()


def _docx_bytes_with_table(paragraph_before: str, rows: list[list[str]]) -> bytes:
    """A DOCX with a paragraph, a table, and a closing paragraph."""
    document = docx.Document()
    document.add_paragraph(paragraph_before)
    table = document.add_table(rows=len(rows), cols=len(rows[0]))
    for r, row in enumerate(rows):
        for c, value in enumerate(row):
            table.cell(r, c).text = value
    document.add_paragraph("End of document.")
    buffer = io.BytesIO()
    document.save(buffer)
    return buffer.getvalue()


def _zip_of_random_file() -> bytes:
    """A real ZIP that is not a DOCX package."""
    buffer = io.BytesIO()
    with zipfile.ZipFile(buffer, "w") as zf:
        zf.writestr("not-a-doc.txt", "just some text")
    return buffer.getvalue()


SINGLE_PARAGRAPH_DOCX = _docx_bytes(
    ["All departments are informed that the annual day will be celebrated."]
)
MULTI_PARAGRAPH_DOCX = _docx_bytes(
    [
        "Notice regarding the internal assessment schedule.",
        "The tests commence from the first Monday of next month.",
        "",
        "   ",  # whitespace-only paragraph is skipped
        "Students must carry their hall tickets.",
    ]
)
TABLE_DOCX = _docx_bytes_with_table(
    "Marks list of the third semester.",
    [
        ["Register No", "Name", "Marks"],
        ["101", "Anita", "87"],
        ["102", "Bhavna", "92"],
    ],
)
WHITESPACE_DOCX = _docx_bytes(["Hello     World\n\n\n   from   the    college"])
SHORT_DOCX = _docx_bytes(["Notice."])
EMPTY_TEXT_DOCX = _docx_bytes(["", "   "])
LEGACY_DOC_BYTES = b"\xd0\xcf\x11\xe0\xa1\xb1\x1a\xe1" + b"\x00" * 100
PLAIN_TEXT_BYTES = b"this is plain text, not a docx"
ZIP_NOT_DOCX = _zip_of_random_file()


# ---------------------------------------------------------------------------
# extract_docx_text
# ---------------------------------------------------------------------------

def test_single_paragraph_from_bytes():
    text = extract_docx_text(SINGLE_PARAGRAPH_DOCX)
    assert "annual day" in text


def test_single_paragraph_from_str_path(tmp_path):
    path = tmp_path / "document.docx"
    path.write_bytes(SINGLE_PARAGRAPH_DOCX)
    text = extract_docx_text(str(path))
    assert "annual day" in text


def test_single_paragraph_from_pathlib_path(tmp_path):
    path = tmp_path / "document.docx"
    path.write_bytes(SINGLE_PARAGRAPH_DOCX)
    text = extract_docx_text(path)
    assert "annual day" in text


def test_multi_paragraph_extraction():
    text = extract_docx_text(MULTI_PARAGRAPH_DOCX)
    assert "internal assessment" in text
    assert "first Monday" in text
    assert "hall tickets" in text
    # empty/whitespace paragraphs contribute nothing
    assert "  " not in text


def test_table_extraction_contains_all_cells():
    text = extract_docx_text(TABLE_DOCX)
    for expected in ("Register No", "Anita", "87", "Bhavna", "92", "101", "Marks"):
        assert expected in text


def test_paragraphs_and_table_in_document_order():
    text = extract_docx_text(TABLE_DOCX)
    assert text.index("Marks list") < text.index("Register No")
    assert text.index("92") < text.index("End of document")


def test_whitespace_is_normalized():
    text = extract_docx_text(WHITESPACE_DOCX)
    assert "  " not in text
    assert "Hello World from the college" in text


def test_short_document_is_accepted():
    text = extract_docx_text(SHORT_DOCX)
    assert text == "Notice."


def test_missing_file_raises_clear_error(tmp_path):
    with pytest.raises(DocxExtractionError, match="not found"):
        extract_docx_text(tmp_path / "missing.docx")


def test_empty_bytes_raise_clear_error():
    with pytest.raises(DocxExtractionError, match="empty"):
        extract_docx_text(b"")


def test_empty_file_raises_clear_error(tmp_path):
    path = tmp_path / "empty.docx"
    path.write_bytes(b"")
    with pytest.raises(DocxExtractionError, match="empty"):
        extract_docx_text(path)


def test_plain_text_bytes_raise_clear_error():
    with pytest.raises(DocxExtractionError, match="not a valid DOCX"):
        extract_docx_text(PLAIN_TEXT_BYTES)


def test_zip_but_not_docx_raises_clear_error():
    with pytest.raises(DocxExtractionError):
        extract_docx_text(ZIP_NOT_DOCX)


def test_legacy_doc_raises_clear_error():
    with pytest.raises(DocxExtractionError, match="legacy Word 97-2003"):
        extract_docx_text(LEGACY_DOC_BYTES)


def test_docx_without_text_raises_clear_error():
    with pytest.raises(DocxExtractionError, match="no extractable text"):
        extract_docx_text(EMPTY_TEXT_DOCX)


# ---------------------------------------------------------------------------
# is_valid_docx
# ---------------------------------------------------------------------------

def test_valid_docx_detected():
    assert is_valid_docx(SINGLE_PARAGRAPH_DOCX) is True


def test_short_docx_detected_as_valid():
    # Regression guard: no minimum-length cutoff for valid short docs.
    assert is_valid_docx(SHORT_DOCX) is True


def test_table_only_content_is_valid():
    assert is_valid_docx(TABLE_DOCX) is True


def test_textless_docx_is_invalid():
    assert is_valid_docx(EMPTY_TEXT_DOCX) is False


def test_plain_text_is_invalid():
    assert is_valid_docx(PLAIN_TEXT_BYTES) is False


def test_legacy_doc_is_invalid():
    assert is_valid_docx(LEGACY_DOC_BYTES) is False


def test_missing_file_is_invalid(tmp_path):
    assert is_valid_docx(tmp_path / "missing.docx") is False


def test_empty_bytes_are_invalid():
    assert is_valid_docx(b"") is False
