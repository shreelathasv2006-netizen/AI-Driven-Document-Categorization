"""
Standalone prediction demonstration for the trained document classifier.

Loads the joblib pipeline saved by train.py and runs a few sample texts
through predict() / predict_proba(), printing the predicted category and
per-class probabilities.

Usage (from the ai-service directory, after `python train.py`):

    python predict_demo.py

NOTE: demonstration predictions only - the model was trained on a tiny
synthetic sample dataset. Correct or incorrect outputs here are NOT
evidence of real-world accuracy.
"""

from __future__ import annotations

import sys

from app.classification.trainer import load_model
from app.core.config import settings

SAMPLE_INPUTS = [
    "The college hereby announces a holiday for all students tomorrow.",
    "The end semester examination will contain five questions.",
    "This course covers database management systems and SQL.",
    "The class schedule for Monday is published below.",
]

SUPPORTED_CATEGORIES = {
    "circular",
    "exam_paper",
    "notice",
    "syllabus",
    "research_paper",
    "certificate",
    "timetable",
}


def main() -> int:
    model = load_model(settings.model_path)
    classes = model.named_steps["clf"].classes_

    predictions = model.predict(SAMPLE_INPUTS)
    probabilities = model.predict_proba(SAMPLE_INPUTS)

    all_valid = True
    for text, pred, probs in zip(SAMPLE_INPUTS, predictions, probabilities):
        valid = pred in SUPPORTED_CATEGORIES
        all_valid = all_valid and valid
        print(f"Input      : {text}")
        print(f"Predicted  : {pred}  (valid category: {valid})")
        ranked = sorted(
            zip(classes, probs), key=lambda kv: kv[1], reverse=True
        )
        for label, prob in ranked:
            print(f"  {label:<15} {prob:.4f}")
        print("-" * 60)

    print(f"All predictions within supported categories: {all_valid}")
    print(
        "Reminder: demonstration predictions from a model trained on a tiny"
    )
    print("synthetic dataset - not a real-world accuracy claim.")
    return 0 if all_valid else 1


if __name__ == "__main__":
    sys.exit(main())
