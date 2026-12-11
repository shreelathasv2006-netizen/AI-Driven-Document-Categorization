"""
Document extraction dispatcher.

Single entry point for document text extraction in the AI-Driven
Document Categorization and Retrieval System. Given uploaded document
bytes and a filename, the dispatcher identifies the document format
and delegates to the matching extractor or the OCR engine:

    .pdf          -> pdf_extractor (digital text layer)
    .pdf (scanned) -> OCR fallback (rasterized pages -> Tesseract)
    .docx         -> docx_extractor
    .png/.jpg/.jpeg -> OCR (Tesseract) directly

Scope:
    - the REST endpoint is a later step

Public API:
    extract_document_text(data, filename) -> str
    detect_document_format(filename, data) -> str
"""

from __future__ import annotations

import logging
from pathlib import PurePosixPath

from app.document_processing.docx_extractor import (
    DocxExtractionError,
    extract_docx_text,
)
from app.document_processing.pdf_extractor import (
    PdfExtractionError,
    extract_pdf_text,
    is_text_based_pdf,
)
from app.ocr.tesseract_engine import OcrError, ocr_image, ocr_pdf

logger = logging.getLogger(__name__)

# Extractor-based formats (text layer / package).
SUPPORTED_EXTENSIONS = {".pdf", ".docx"}

# Image formats routed to the OCR engine.
IMAGE_EXTENSIONS = {".png", ".jpg", ".jpeg"}

# All extensions the dispatcher can handle in some way.
ALL_SUPPORTED_EXTENSIONS = SUPPORTED_EXTENSIONS | IMAGE_EXTENSIONS

# Legacy Word 97-2003 documents get a dedicated hint.
_LEGACY_EXTENSIONS = {".doc"}

# Magic bytes for content validation before dispatch.
_PDF_MAGIC = b"%PDF"
_DOCX_MAGIC = b"PK"


class DocumentProcessingError(ValueError):
    """Dispatcher-level failure: empty input, unsupported file type,
    extension/content mismatch, an OCR failure, or an underlying
    extraction failure (chained, with the original reason preserved)."""


def _validate_inputs(data: bytes, filename: str) -> None:
    if not isinstance(data, (bytes, bytearray)) or len(data) == 0:
        raise DocumentProcessingError(
            "Document input is empty (0 bytes). Provide a valid document file."
        )
    if not filename or not str(filename).strip():
        raise DocumentProcessingError(
            "Filename is empty. Provide the original file name including "
            "its extension (.pdf, .docx, .png, .jpg or .jpeg)."
        )


def _extension_of(filename: str) -> str:
    """Return the lowercase extension (with dot) of the filename."""
    suffix = PurePosixPath(str(filename).strip()).suffix.lower()
    return suffix


def _reject_unsupported(extension: str, filename: str) -> None:
    """Raise a clear, extension-specific error for unsupported types."""
    if extension in _LEGACY_EXTENSIONS:
        raise DocumentProcessingError(
            "Legacy Word 97-2003 '.doc' files are not supported. "
            "Please save (or export) the document as a modern '.docx' "
            "file and upload again."
        )
    raise DocumentProcessingError(
        f"Unsupported file type '{extension or '(no extension)'}' "
        f"for '{filename}'. Supported formats are .pdf, .docx, "
        f".png, .jpg and .jpeg."
    )


def _validate_magic(extension: str, data: bytes) -> None:
    """Cross-check the file content against the extension.

    Image formats are not checked here: their bytes are validated by
    the image library inside the OCR engine.
    """
    if extension == ".pdf" and not data.startswith(_PDF_MAGIC):
        raise DocumentProcessingError(
            "The file has a .pdf name but its content is not a PDF "
            "(missing %PDF header). The file may be renamed, corrupted, "
            "or in another format."
        )
    if extension == ".docx" and not data.startswith(_DOCX_MAGIC):
        raise DocumentProcessingError(
            "The file has a .docx name but its content is not a DOCX "
            "package (missing ZIP header). The file may be renamed, "
            "corrupted, or in another format."
        )


def _ensure_supported(extension: str, filename: str) -> None:
    """Raise a clear error for any extension we cannot handle."""
    if extension not in ALL_SUPPORTED_EXTENSIONS:
        _reject_unsupported(extension, str(filename))


def detect_document_format(filename: str, data: bytes) -> str:
    """
    Identify the document format from the filename and content.

    Args:
        filename: original file name (extension is authoritative).
        data: raw document bytes.

    Returns:
        'pdf', 'docx' or 'image'.

    Raises:
        DocumentProcessingError: for empty input, unsupported file
            types, or an extension/content mismatch.
    """
    _validate_inputs(data, filename)
    extension = _extension_of(filename)
    _ensure_supported(extension, str(filename))

    if extension in IMAGE_EXTENSIONS:
        return "image"

    _validate_magic(extension, bytes(data))
    return "pdf" if extension == ".pdf" else "docx"


def _extract_pdf(data: bytes) -> str:
    """
    Extract PDF text: digital text layer first, OCR fallback for
    scanned documents.

    OCR is triggered only when the PDF parses correctly but has no
    extractable text (i.e. a scanned document). Corrupt, encrypted or
    invalid PDFs fail with the original extractor error and are never
    sent to OCR.
    """
    try:
        return extract_pdf_text(data)
    except PdfExtractionError as exc:
        # Only a parseable-but-textless PDF is a candidate for OCR.
        # is_text_based_pdf returns False for corrupt/encrypted files
        # too, so we verify the PDF rasterizes before falling back.
        if is_text_based_pdf(data):
            # A parse failure after a successful text check should not
            # happen; surface the original error.
            raise DocumentProcessingError(str(exc)) from exc

        from app.ocr.pdf_rasterizer import RasterizationError

        try:
            ocr_text = ocr_pdf(data)
        except RasterizationError as raster_error:
            # The PDF does not rasterize (corrupt/encrypted/invalid):
            # the original extraction error is the truthful reason.
            raise DocumentProcessingError(str(exc)) from raster_error
        except OcrError as ocr_error:
            raise DocumentProcessingError(str(ocr_error)) from ocr_error

        logger.info("Fell back to OCR for a scanned PDF document")
        return ocr_text


def extract_document_text(data: bytes, filename: str) -> str:
    """
    Extract the text of an uploaded document.

    Routing:
        .pdf          - embedded text layer, or OCR if the (valid)
                        PDF has no text layer (scanned document)
        .docx         - DOCX extractor (never OCR)
        .png/.jpg/.jpeg - OCR (Tesseract)

    Args:
        data: raw document bytes.
        filename: original file name; the (case-insensitive) extension
            selects the format.

    Returns:
        The extracted text as a plain, cleaned string (whitespace
        normalized by the underlying extractor or the OCR engine).

    Raises:
        DocumentProcessingError: for empty input, missing filename,
            unsupported file types (with a dedicated message for
            legacy .doc), extension/content mismatch, Tesseract being
            unavailable, or any extraction/OCR failure (original
            message preserved, cause chained).
    """
    data = bytes(data)
    _validate_inputs(data, filename)

    extension = _extension_of(filename)
    _ensure_supported(extension, str(filename))

    if extension in IMAGE_EXTENSIONS:
        try:
            text = ocr_image(data)
        except OcrError as exc:
            raise DocumentProcessingError(str(exc)) from exc
        logger.info(
            "Extracted text from image '%s' via OCR (%d characters)",
            filename,
            len(text),
        )
        return text

    _validate_magic(extension, data)

    if extension == ".pdf":
        text = _extract_pdf(data)
    else:
        try:
            text = extract_docx_text(data)
        except DocxExtractionError as exc:
            raise DocumentProcessingError(str(exc)) from exc

    logger.info(
        "Extracted text from %s document '%s' (%d characters)",
        extension.lstrip(".").upper(),
        filename,
        len(text),
    )
    return text
