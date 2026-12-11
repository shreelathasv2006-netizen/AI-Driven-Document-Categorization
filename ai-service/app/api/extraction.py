"""
Document-extraction API router.

POST /api/v1/extract
    Request : multipart/form-data, field 'file' (the uploaded document)
    Returns: the original filename, the detected format and the
             extracted text (text layer, or OCR for images and
             scanned PDFs).

The router contains NO extraction logic: it validates the upload
(presence, size), delegates to the existing dispatcher
(detect_document_format / extract_document_text) and maps
DocumentProcessingError messages onto HTTP status codes.

Status-code contract:
    400 - empty upload (0 bytes) or missing/empty filename
    413 - upload exceeds the configured maximum size (50 MB default)
    415 - unsupported file extension (.pdf, .docx, .png, .jpg, .jpeg only)
    422 - valid extension but invalid/corrupt/encrypted/mismatched
          content, or no text could be extracted
    503 - the Tesseract OCR engine is unavailable
    500 - unexpected internal error (details logged, not exposed)
"""

from __future__ import annotations

import logging

from fastapi import APIRouter, File, HTTPException, UploadFile, status

from app.core.config import settings
from app.document_processing.dispatcher import (
    DocumentProcessingError,
    detect_document_format,
    extract_document_text,
)
from app.schemas.extraction import ExtractionResponse

logger = logging.getLogger(__name__)

router = APIRouter(tags=["Extraction"])

# Message markers from the dispatcher's documented error contract,
# used to pick the HTTP status. Everything else is unprocessable
# content (422).
_TESSERACT_UNAVAILABLE_MARKERS = (
    "OCR is not available",
    "Tesseract program was not found",
)
_UNSUPPORTED_TYPE_MARKERS = (
    "Unsupported file type",
    "Legacy Word 97-2003",
)
_BAD_REQUEST_MARKERS = (
    "Document input is empty",
    "Filename is empty",
)


def _http_status_for(exc: DocumentProcessingError) -> int:
    """Map a dispatcher error message onto an HTTP status code."""
    message = str(exc)

    if any(marker in message for marker in _TESSERACT_UNAVAILABLE_MARKERS):
        return status.HTTP_503_SERVICE_UNAVAILABLE
    if any(marker in message for marker in _UNSUPPORTED_TYPE_MARKERS):
        return status.HTTP_415_UNSUPPORTED_MEDIA_TYPE
    if any(marker in message for marker in _BAD_REQUEST_MARKERS):
        return status.HTTP_400_BAD_REQUEST
    return status.HTTP_422_UNPROCESSABLE_ENTITY


def _read_upload(file: UploadFile) -> tuple[bytes, str]:
    """Read and pre-validate the upload (filename, bytes, size)."""
    filename = (file.filename or "").strip()
    if not filename:
        raise HTTPException(
            status_code=status.HTTP_400_BAD_REQUEST,
            detail=(
                "Uploaded file has no filename. Provide the original "
                "file name including its extension (.pdf, .docx, "
                ".png, .jpg or .jpeg)."
            ),
        )

    data = file.file.read()

    if not data:
        raise HTTPException(
            status_code=status.HTTP_400_BAD_REQUEST,
            detail=(
                "Uploaded document is empty (0 bytes). "
                "Provide a valid document file."
            ),
        )

    if len(data) > settings.max_upload_bytes:
        raise HTTPException(
            status_code=status.HTTP_413_REQUEST_ENTITY_TOO_LARGE,
            detail=(
                f"Uploaded document is too large "
                f"({len(data)} bytes; limit "
                f"{settings.max_upload_bytes} bytes). "
                f"Maximum upload size is 50 MB."
            ),
        )

    return data, filename


@router.post(
    "/extract",
    response_model=ExtractionResponse,
    summary="Extract the text of an uploaded document",
    description=(
        "Accepts a PDF (text layer or scanned, with OCR fallback), "
        "DOCX, PNG, JPG or JPEG document and returns its extracted "
        "text. Unsupported formats and unreadable documents are "
        "rejected with a clear error message."
    ),
)
async def extract_document(
    file: UploadFile = File(..., description="The document to extract"),
) -> ExtractionResponse:
    """
    Extract text from an uploaded document.

    All extraction and OCR logic lives in the existing dispatcher
    (app.document_processing.dispatcher); this endpoint only validates
    the upload, delegates, and maps errors to HTTP responses.
    """
    data, filename = _read_upload(file)

    try:
        detected_format = detect_document_format(filename, data)
        text = extract_document_text(data, filename)
    except DocumentProcessingError as exc:
        raise HTTPException(
            status_code=_http_status_for(exc), detail=str(exc)
        ) from exc
    except Exception as exc:  # unexpected: log details, hide from client
        logger.exception("Unexpected failure while extracting '%s'", filename)
        raise HTTPException(
            status_code=status.HTTP_500_INTERNAL_SERVER_ERROR,
            detail=(
                "The document could not be processed due to an "
                "unexpected internal error."
            ),
        ) from exc

    return ExtractionResponse(
        filename=filename,
        format=detected_format,
        text=text,
        character_count=len(text),
    )
