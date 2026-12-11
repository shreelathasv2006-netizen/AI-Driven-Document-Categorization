"""
Classification API router.

POST /api/v1/categorize
    Body   : {"text": "<document text>"}
    Returns: predicted category, its confidence, and the full
             category-to-probability mapping.

The trained pipeline is loaded once per process (lazily on the first
request) via the existing load_model() from app/classification/trainer.py.
"""

from __future__ import annotations

from functools import lru_cache

import numpy as np
from fastapi import APIRouter, HTTPException, status

from app.classification.trainer import load_model
from app.core.config import settings
from app.schemas.categorization import CategorizeRequest, CategorizeResponse

router = APIRouter(tags=["Classification"])


@lru_cache(maxsize=1)
def get_model():
    """
    Load the trained pipeline once per process.

    Cached with lru_cache so every subsequent request reuses the same
    pipeline object - no per-request joblib deserialisation. Reuses the
    existing load_model() from the trainer module (no duplication).
    """
    try:
        return load_model(settings.model_path)
    except FileNotFoundError as exc:
        raise HTTPException(
            status_code=status.HTTP_503_SERVICE_UNAVAILABLE,
            detail=(
                "Classification model is not available. "
                "Train it first with 'python train.py'."
            ),
        ) from exc


@router.post(
    "/categorize",
    response_model=CategorizeResponse,
    summary="Classify a document into one of the supported categories",
)
async def categorize(request: CategorizeRequest) -> CategorizeResponse:
    """
    Classify the provided document text.

    The request is validated by CategorizeRequest (empty or
    whitespace-only text is rejected with HTTP 422 before reaching here).
    """
    model = get_model()

    text = request.text

    prediction = model.predict([text])
    probabilities = model.predict_proba([text])

    classes: list[str] = [str(c) for c in model.named_steps["clf"].classes_]
    prob_row: np.ndarray = probabilities[0]

    prob_map = {cls: round(float(p), 4) for cls, p in zip(classes, prob_row)}
    predicted_category = str(prediction[0])
    confidence = round(float(prob_map[predicted_category]), 4)

    return CategorizeResponse(
        predicted_category=predicted_category,
        confidence=confidence,
        probabilities=prob_map,
    )
