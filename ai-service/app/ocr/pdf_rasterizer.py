"""
PDF page rasterization for OCR.

Renders each page of a PDF document to an in-memory PNG image using
PyMuPDF, so scanned pages can be passed to the Tesseract OCR engine.

Scope (deliberately limited):
    - rendering only; no OCR logic here (see tesseract_engine.py)
    - the modern 'import pymupdf' style is used (not the deprecated
      'import fitz')

Public API:
    render_pdf_pages(data, dpi) -> list[bytes]
"""

from __future__ import annotations

import logging

import pymupdf

logger = logging.getLogger(__name__)


class RasterizationError(ValueError):
    """Raised when a PDF cannot be rendered to page images, with a
    clear, user-facing reason attached."""


def render_pdf_pages(data: bytes, dpi: int = 200) -> list[bytes]:
    """
    Render every page of a PDF to PNG image bytes.

    Args:
        data: raw PDF bytes.
        dpi: rendering resolution in dots per inch. 200 dpi is a good
            balance between OCR accuracy and speed for typical scanned
            college documents.

    Returns:
        One PNG byte string per page, in page order.

    Raises:
        RasterizationError: with a clear reason if the bytes are not a
            valid PDF, the PDF is encrypted, or it contains no pages.
    """
    if not data:
        raise RasterizationError(
            "PDF input is empty (0 bytes); cannot render pages for OCR."
        )

    try:
        document = pymupdf.open(stream=data, filetype="pdf")
    except Exception as exc:
        raise RasterizationError(
            f"The file could not be opened as a PDF for OCR rendering "
            f"({exc})."
        ) from exc

    try:
        if document.needs_pass:
            raise RasterizationError(
                "The PDF is password-protected/encrypted. "
                "Encrypted PDFs are not supported."
            )

        page_count = document.page_count
        if page_count == 0:
            raise RasterizationError("The PDF contains no pages.")

        zoom = dpi / 72.0
        matrix = pymupdf.Matrix(zoom, zoom)

        pages: list[bytes] = []
        for page in document:
            try:
                pixmap = page.get_pixmap(matrix=matrix)
                pages.append(pixmap.tobytes("png"))
            except Exception as exc:
                raise RasterizationError(
                    f"Rendering failed on page {len(pages) + 1} "
                    f"({exc})."
                ) from exc
    finally:
        document.close()

    logger.info(
        "Rendered %d PDF page(s) to images at %d dpi", len(pages), dpi
    )
    return pages
