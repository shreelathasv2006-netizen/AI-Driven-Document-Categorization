"""
FastAPI router: OCR endpoints.

Routes
------
POST /api/v1/ocr/extract   – Extract text from an uploaded file via Google Vision
GET  /api/v1/ocr/health    – Check whether OCR credentials are configured
"""

import logging
from typing import Annotated

from fastapi import APIRouter, File, HTTPException, UploadFile, status

from app.core.config import get_settings
from app.ocr.ocr_service import OcrService
from app.ocr.vision_client import is_credentials_configured
from app.schemas.ocr_schemas import OcrHealthResponse, OcrResponse

logger = logging.getLogger(__name__)

router = APIRouter(prefix="/api/v1/ocr", tags=["OCR"])

# Supported MIME types for OCR
SUPPORTED_MIME_TYPES = {
    "image/jpeg",
    "image/jpg",
    "image/png",
    "application/pdf",
}

# Maximum upload size (20 MB) — enforced here before reading into memory
MAX_UPLOAD_BYTES = 20 * 1024 * 1024


# -------------------------------------------------------------------------
# Dependency: shared OcrService instance
# -------------------------------------------------------------------------

def _get_ocr_service() -> OcrService:
    settings = get_settings()
    return OcrService(language_hint=settings.ocr_language)


# -------------------------------------------------------------------------
# Endpoints
# -------------------------------------------------------------------------


@router.post(
    "/extract",
    response_model=OcrResponse,
    summary="Extract text from a document via OCR",
    description=(
        "Accepts a PDF, JPEG, or PNG file and returns the text extracted by "
        "Google Cloud Vision DOCUMENT_TEXT_DETECTION. "
        "Called by the Spring Boot backend after determining that a document "
        "requires OCR (scanned PDF or image)."
    ),
)
async def extract_text(
    file: Annotated[UploadFile, File(description="PDF, JPEG, or PNG file to process")],
) -> OcrResponse:
    settings = get_settings()

    # ----- Validate MIME type -----
    content_type = (file.content_type or "").lower().strip()
    if content_type not in SUPPORTED_MIME_TYPES:
        raise HTTPException(
            status_code=status.HTTP_415_UNSUPPORTED_MEDIA_TYPE,
            detail=(
                f"Unsupported file type: '{content_type}'. "
                f"Accepted types: {', '.join(sorted(SUPPORTED_MIME_TYPES))}"
            ),
        )

    # ----- Read bytes (enforces size limit) -----
    file_bytes = await file.read(MAX_UPLOAD_BYTES + 1)
    if len(file_bytes) > MAX_UPLOAD_BYTES:
        raise HTTPException(
            status_code=status.HTTP_413_REQUEST_ENTITY_TOO_LARGE,
            detail=f"File exceeds maximum allowed size of {MAX_UPLOAD_BYTES // (1024 * 1024)} MB",
        )
    if not file_bytes:
        raise HTTPException(
            status_code=status.HTTP_400_BAD_REQUEST,
            detail="Uploaded file is empty",
        )

    logger.info(
        "OCR request: file='%s' type='%s' size=%d bytes",
        file.filename, content_type, len(file_bytes),
    )

    # ----- Run OCR -----
    ocr_service = _get_ocr_service()
    result = ocr_service.extract_text(
        file_bytes=file_bytes,
        mime_type=content_type,
        filename=file.filename or "",
    )

    return OcrResponse(
        text=result.text,
        status=result.status,
        error=result.error,
        page_count=result.page_count,
        provider=settings.ocr_provider,
    )


@router.get(
    "/health",
    response_model=OcrHealthResponse,
    summary="Check OCR service health and credential status",
)
async def ocr_health() -> OcrHealthResponse:
    settings     = get_settings()
    creds_ok     = is_credentials_configured()

    if creds_ok:
        message = "Google Cloud Vision credentials are configured."
    else:
        message = (
            "GOOGLE_APPLICATION_CREDENTIALS is not set or the file does not exist. "
            "OCR calls will fail until credentials are configured. "
            "See ai-service/.env.example for setup instructions."
        )

    return OcrHealthResponse(
        status="ready" if creds_ok else "unconfigured",
        provider=settings.ocr_provider,
        credentials_configured=creds_ok,
        message=message,
    )
