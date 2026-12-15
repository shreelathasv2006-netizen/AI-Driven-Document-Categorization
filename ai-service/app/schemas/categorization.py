"""
Pydantic request/response schemas for the classification API.
"""

from __future__ import annotations

from pydantic import BaseModel, Field, field_validator


class CategorizeRequest(BaseModel):
    """Request body for POST /api/v1/categorize."""

    text: str = Field(
        ...,
        min_length=1,
        description="The document text (already extracted/OCR'd) to classify.",
        examples=[
            "All departments are informed that the college will remain "
            "closed on account of the annual day celebration."
        ],
    )

    @field_validator("text")
    @classmethod
    def text_must_not_be_blank(cls, value: str) -> str:
        """Reject empty and whitespace-only text (results in HTTP 422)."""
        stripped = value.strip()
        if not stripped:
            raise ValueError(
                "Document text must not be empty or whitespace-only."
            )
        # Normalise: return the stripped text so the model never sees
        # meaningless leading/trailing whitespace.
        return stripped


class CategorizeResponse(BaseModel):
    """Response body for POST /api/v1/categorize."""

    predicted_category: str = Field(
        ...,
        description="Predicted document category (one of the seven supported labels).",
    )
    confidence: float = Field(
        ...,
        ge=0.0,
        le=1.0,
        description="Probability assigned to the predicted category.",
    )
    probabilities: dict[str, float] = Field(
        ...,
        description="Probability for every supported category.",
    )
