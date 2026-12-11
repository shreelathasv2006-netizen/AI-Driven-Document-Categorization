"""
AI-Driven Document Categorization - Training CLI
=================================================

Trains the TF-IDF + LogisticRegression document classifier on
dataset/documents.csv and saves the pipeline to models/.

Usage (run from the ai-service directory):

    python train.py

Options:
    --dataset PATH    Path to the labelled CSV (default: dataset/documents.csv)
    --model-dir DIR   Directory for the saved model (default: models/)
    --test-size FLOAT Hold-out fraction for the development evaluation
                      (default 0.25)

Environment variables (see app/core/config.py):
    AI_DATASET_PATH, AI_MODEL_DIR, AI_MODEL_FILENAME

Development reference metrics are printed after training. The bundled
dataset is tiny and synthetic; the numbers must not be quoted as
real-world performance.
"""

from __future__ import annotations

import argparse
import logging
import sys
from pathlib import Path

from app.classification.trainer import (
    DatasetValidationError,
    format_report,
    load_dataset,
    save_model,
    train,
)
from app.core.config import settings


def parse_args(argv: list[str] | None = None) -> argparse.Namespace:
    parser = argparse.ArgumentParser(
        description="Train the document classification model."
    )
    parser.add_argument(
        "--dataset",
        type=Path,
        default=None,
        help=(
            "Path to the labelled CSV dataset "
            f"(default: {settings.dataset_path})"
        ),
    )
    parser.add_argument(
        "--model-dir",
        type=Path,
        default=None,
        help=f"Directory for the saved model (default: {settings.model_dir})",
    )
    parser.add_argument(
        "--test-size",
        type=float,
        default=0.25,
        help="Hold-out fraction for development evaluation (default: 0.25)",
    )
    return parser.parse_args(argv)


def main(argv: list[str] | None = None) -> int:
    logging.basicConfig(level=logging.INFO, format="%(levelname)s  %(message)s")

    args = parse_args(argv)

    dataset_path = args.dataset if args.dataset is not None else settings.dataset_path
    model_dir = args.model_dir if args.model_dir is not None else settings.model_dir
    model_path = model_dir / settings.model_filename

    try:
        df = load_dataset(dataset_path)
    except DatasetValidationError as exc:
        logging.error("Dataset validation failed: %s", exc)
        return 1

    pipeline, metrics = train(df, test_size=args.test_size)

    print()
    print(format_report(metrics))
    print()

    save_model(pipeline, model_path)

    classes = pipeline.named_steps["clf"].classes_.tolist()
    print(f"Classes learned ({len(classes)}): {classes}")
    print(f"Model saved to: {model_path}")
    print()
    print(
        "Reminder: evaluation metrics above come from the small synthetic"
    )
    print(
        "sample dataset and are for development reference only - not a"
    )
    print("real-world performance claim.")
    return 0


if __name__ == "__main__":
    sys.exit(main())
