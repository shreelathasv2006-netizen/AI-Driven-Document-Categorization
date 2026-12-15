"""
Pydantic request/response schemas for the document-extraction API.
"""

from __future__ import annotations

from pydantic import BaseModel, Field


class ExtractionResponse(BaseModel):
    """Response body for POST /api/v1/extract."""

    filename: str = Field(
        ...,
        description="Original file name of the uploaded document.",
    )
    format: str = Field(
        ...,
        description=(
            "Detected document format: 'pdf' (text layer), 'docx' "
            "or 'image'. Scanned PDFs are also reported as 'pdf'; "
            "their text comes from the OCR fallback."
        ),
    )
    text: str = Field(
        ...,
        description=(
            "Extracted plain text of the document, whitespace "
            "normalized (from the embedded text layer, or OCR for "
            "images and scanned PDFs)."
        ),
    )
    character_count: int = Field(
        ...,
        ge=0,
        description="Number of characters in the extracted text.",
    )
