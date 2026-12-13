"""
Tesseract OCR engine wrapper.

Provides local OCR for image documents (PNG/JPG/JPEG) and scanned
PDFs, using pytesseract + Pillow (images) and the PyMuPDF-based
rasterizer (PDF pages). No cloud or paid OCR APIs are used.

Public API:
    is_tesseract_available()      -> bool
    ocr_image(data, language)     -> str
    ocr_pdf(data, dpi, language)  -> str
"""

from __future__ import annotations

import io
import logging
import re

import pytesseract
from PIL import Image, UnidentifiedImageError

from app.core.config import settings
from app.ocr.pdf_rasterizer import RasterizationError, render_pdf_pages

logger = logging.getLogger(__name__)

_WHITESPACE_RUN = re.compile(r"\s+")


class OcrError(ValueError):
    """Raised when OCR cannot produce text, with a clear, user-facing
    reason attached."""


def _ensure_command() -> None:
    """Apply the configured Tesseract executable override, if any."""
    if settings.tesseract_cmd:
        pytesseract.pytesseract.tesseract_cmd = settings.tesseract_cmd


def is_tesseract_available() -> bool:
    """
    Check whether a working Tesseract binary is reachable.

    Returns True when pytesseract can query the engine version, False
    on any failure (not installed, not on PATH, wrong override).
    Never raises.
    """
    try:
        _ensure_command()
        pytesseract.get_tesseract_version()
        return True
    except Exception:
        return False


def _check_engine() -> None:
    """Raise a clear error when Tesseract is unavailable."""
    _ensure_command()
    try:
        pytesseract.get_tesseract_version()
    except Exception as exc:
        raise OcrError(
            "OCR is not available: the Tesseract program was not found. "
            "Install Tesseract (e.g. the UB-Mannheim Windows build), "
            "make sure it is on PATH, or set TESSERACT_CMD to the full "
            f"path of tesseract.exe. (Details: {exc})"
        ) from exc


def _normalize_text(text: str) -> str:
    """Collapse whitespace runs, mirroring the extractors."""
    return _WHITESPACE_RUN.sub(" ", text).strip()


def ocr_image(
    data: bytes,
    language: str | None = None,
) -> str:
    """
    Run OCR on a single image (PNG, JPG/JPEG).

    Args:
        data: raw image bytes.
        language: Tesseract language code; defaults to the configured
            OCR_LANGUAGE (e.g. 'eng').

    Returns:
        The recognized text, whitespace-normalized.

    Raises:
        OcrError: if Tesseract is unavailable, the bytes are not a
            loadable image, the language data is missing, or no text
            could be recognized.
    """
    _check_engine()
    lang = language or settings.ocr_language

    try:
        image = Image.open(io.BytesIO(data))
        image.load()
    except (UnidentifiedImageError, OSError) as exc:
        raise OcrError(
            "The file is not a valid image (PNG, JPG or JPEG expected) "
            f"and could not be processed by OCR ({exc})."
        ) from exc

    try:
        raw = pytesseract.image_to_string(image, lang=lang)
    except Exception as exc:
        message = str(exc)
        if "Failed to load" in message or "tessdata" in message.lower():
            raise OcrError(
                f"OCR language '{lang}' is not installed for Tesseract. "
                f"Install the corresponding language data "
                f"(tessdata) or set OCR_LANGUAGE to an available code "
                f"such as 'eng'. (Details: {exc})"
            ) from exc
        raise OcrError(f"OCR failed ({exc}).") from exc

    text = _normalize_text(raw)

    if not text:
        raise OcrError(
            "OCR could not recognize any text. The image may be blank, "
            "of very low quality, or contain text in a language that is "
            "not configured for OCR."
        )

    logger.info("OCR extracted %d characters from an image", len(text))
    return text


def ocr_pdf(
    data: bytes,
    dpi: int | None = None,
    language: str | None = None,
) -> str:
    """
    Run OCR on a scanned PDF by rendering its pages and OCRing each.

    Args:
        data: raw PDF bytes (a parseable PDF without a text layer).
        dpi: rendering resolution; defaults to the configured OCR_DPI.
        language: Tesseract language code; defaults to OCR_LANGUAGE.

    Returns:
        The recognized text of all pages joined with blank lines,
        whitespace-normalized.

    Raises:
        RasterizationError: if the bytes are not a renderable PDF
            (invalid, corrupt, encrypted, page-less). This is NOT
            wrapped in OcrError so callers can distinguish an
            invalid document from an OCR engine failure.
        OcrError: if Tesseract is unavailable or no text could be
            recognized on any page.
    """
    try:
        pages = render_pdf_pages(data, dpi=dpi or settings.ocr_dpi)
    except RasterizationError:
        raise

    _check_engine()

    page_texts: list[str] = []
    for index, page_bytes in enumerate(pages):
        try:
            raw = pytesseract.image_to_string(
                Image.open(io.BytesIO(page_bytes)),
                lang=language or settings.ocr_language,
            )
        except Exception as exc:
            raise OcrError(
                f"OCR failed on page {index + 1} of the PDF ({exc})."
            ) from exc
        text = _normalize_text(raw)
        if text:
            page_texts.append(text)

    if not page_texts:
        raise OcrError(
            "OCR could not recognize any text in the PDF. The pages "
            "may be blank, of very low quality, or contain text in a "
            "language that is not configured for OCR."
        )

    logger.info(
        "OCR extracted text from %d of %d PDF page(s)",
        len(page_texts),
        len(pages),
    )
    return "\n\n".join(page_texts)
