"""
Pydantic schemas for the OCR API.

The request schema uses FastAPI's UploadFile (not modelled here — declared
directly in the route). The response schema is shared between the FastAPI
router and the Spring Boot client (OcrOrchestrationService.OcrServiceResponse).

Spring Boot deserialization contract:
  {
    "text":   "<extracted text or null>",
    "status": "success" | "empty" | "error",
    "error":  "<error message or null>"
  }
"""

from pydantic import BaseModel, Field
from typing import Optional


class OcrResponse(BaseModel):
    """
    Response body returned by POST /api/v1/ocr/extract.

    Both the FastAPI router and the Spring Boot RestTemplate client rely on
    this shape. Do not rename fields without updating
    OcrOrchestrationService.OcrServiceResponse in the backend.
    """

    text: Optional[str] = Field(
        default=None,
        description="Extracted text from the document. Null when no text was detected or on error.",
    )
    status: str = Field(
        description="'success' when text was extracted, 'empty' when the document had no detectable text, 'error' on failure.",
    )
    error: Optional[str] = Field(
        default=None,
        description="Error message when status is 'error'. Null otherwise.",
    )
    page_count: Optional[int] = Field(
        default=None,
        description="Number of pages processed (for PDFs rendered to images).",
    )
    provider: str = Field(
        default="google_vision",
        description="OCR provider used for this request.",
    )


class OcrHealthResponse(BaseModel):
    """Response body for GET /api/v1/ocr/health."""

    status: str
    provider: str
    credentials_configured: bool
    message: str
