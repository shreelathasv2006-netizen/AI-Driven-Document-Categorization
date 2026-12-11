"""
Document classification training pipeline.

Builds a scikit-learn Pipeline:
    TfidfVectorizer -> LogisticRegression

trains it on the labelled dataset, prints a development-reference
classification report, and persists the fitted pipeline with joblib.

NOTE: the bundled sample dataset is tiny and synthetic. Any metrics
printed here are for development reference only and must never be
quoted as real-world performance. See dataset/README.md.
"""

from __future__ import annotations

import logging
from pathlib import Path

import joblib
import pandas as pd
from sklearn.feature_extraction.text import TfidfVectorizer
from sklearn.linear_model import LogisticRegression
from sklearn.metrics import accuracy_score, classification_report
from sklearn.model_selection import train_test_split
from sklearn.pipeline import Pipeline

from app.core.config import settings

logger = logging.getLogger(__name__)

REQUIRED_COLUMNS = ("text", "label")


class DatasetValidationError(ValueError):
    """Raised when the dataset fails structural validation."""


def load_dataset(path: Path | None = None) -> pd.DataFrame:
    """
    Load and validate the labelled dataset CSV.

    Validation performed:
      - the file exists and is readable
      - the dataset is not empty
      - the required 'text' and 'label' columns are present
      - no missing (NaN) text or label values
      - no blank/whitespace-only text values
      - labels are non-empty and lowercase
    """
    csv_path = Path(path) if path is not None else settings.dataset_path

    if not csv_path.is_file():
        raise DatasetValidationError(f"Dataset file not found: {csv_path}")

    try:
        df = pd.read_csv(csv_path)
    except pd.errors.EmptyDataError as exc:
        raise DatasetValidationError(f"Dataset file is empty: {csv_path}") from exc

    for column in REQUIRED_COLUMNS:
        if column not in df.columns:
            raise DatasetValidationError(
                f"Dataset is missing required column '{column}'. "
                f"Expected columns: {list(REQUIRED_COLUMNS)}"
            )

    if len(df) == 0:
        raise DatasetValidationError("Dataset contains no records")

    text_label_columns = list(REQUIRED_COLUMNS)
    if df[text_label_columns].isna().any().any():
        missing = df[text_label_columns].isna().sum()
        raise DatasetValidationError(
            f"Dataset contains missing values in required columns: "
            f"{ {k: int(v) for k, v in missing.items() if v > 0} }"
        )

    blank_text = df["text"].astype(str).str.strip().eq("")
    if blank_text.any():
        raise DatasetValidationError(
            f"Dataset contains {int(blank_text.sum())} record(s) with blank text"
        )

    blank_label = df["label"].astype(str).str.strip().eq("")
    if blank_label.any():
        raise DatasetValidationError(
            f"Dataset contains {int(blank_label.sum())} record(s) with a blank label"
        )

    non_lower = ~df["label"].str.islower()
    if non_lower.any():
        bad_labels = df.loc[non_lower, "label"].unique().tolist()
        raise DatasetValidationError(
            f"Labels must be lowercase. Found: {bad_labels}"
        )

    n_classes = df["label"].nunique()
    if n_classes < 2:
        raise DatasetValidationError(
            "Dataset must contain at least two distinct labels to train a classifier"
        )

    logger.info(
        "Loaded %d records with %d classes from %s",
        len(df), n_classes, csv_path,
    )
    return df


def build_pipeline() -> Pipeline:
    """
    Build the classification pipeline.

    TF-IDF with unigrams + bigrams feeding a multinomial-capable
    LogisticRegression classifier. Hyperparameters are deliberately
    simple for the development dataset; tune once real data arrives.
    """
    vectorizer = TfidfVectorizer(
        lowercase=True,
        stop_words="english",
        ngram_range=(1, 2),
        min_df=1,
        sublinear_tf=True,
    )
    classifier = LogisticRegression(
        max_iter=1000,
        C=10.0,
        class_weight="balanced",
        random_state=42,
    )
    return Pipeline(
        steps=[
            ("tfidf", vectorizer),
            ("clf", classifier),
        ]
    )


def train(
    df: pd.DataFrame,
    test_size: float = 0.25,
    random_state: int = 42,
) -> tuple[Pipeline, dict]:
    """
    Train the pipeline.

    Performs a stratified train/test split, evaluates on the held-out
    portion and returns the metrics dict. The returned pipeline is
    re-fitted on the full dataset so it can be saved for inference.

    The evaluation numbers are DEVELOPMENT REFERENCE ONLY - the bundled
    sample dataset is far too small for meaningful performance claims.
    """
    X_train, X_test, y_train, y_test = train_test_split(
        df["text"],
        df["label"],
        test_size=test_size,
        random_state=random_state,
        stratify=df["label"],
    )

    # Evaluation pipeline on the hold-out split
    eval_pipeline = build_pipeline()
    eval_pipeline.fit(X_train, y_train)
    y_pred = eval_pipeline.predict(X_test)

    report = classification_report(
        y_test, y_pred, zero_division=0, output_dict=True
    )
    metrics = {
        "accuracy": float(accuracy_score(y_test, y_pred)),
        "classification_report": report,
        "train_records": len(X_train),
        "test_records": len(X_test),
    }

    # Final pipeline fitted on all available data
    final_pipeline = build_pipeline()
    final_pipeline.fit(df["text"], df["label"])

    return final_pipeline, metrics


def save_model(
    pipeline: Pipeline,
    model_path: Path | None = None,
) -> Path:
    """Persist the fitted pipeline with joblib. Returns the saved path."""
    save_path = Path(model_path) if model_path is not None else settings.model_path
    save_path.parent.mkdir(parents=True, exist_ok=True)
    joblib.dump(pipeline, save_path)
    logger.info("Model saved to %s", save_path)
    return save_path


def load_model(model_path: Path | None = None) -> Pipeline:
    """Load a persisted pipeline with joblib."""
    load_path = Path(model_path) if model_path is not None else settings.model_path
    if not load_path.is_file():
        raise FileNotFoundError(
            f"Trained model not found at {load_path}. Run 'python train.py' first."
        )
    return joblib.load(load_path)


def format_report(metrics: dict) -> str:
    """Human-readable evaluation summary with the dataset caveat."""
    report = metrics["classification_report"]
    lines = [
        "=== Development evaluation (hold-out split) ===",
        f"Train records : {metrics['train_records']}",
        f"Test records  : {metrics['test_records']}",
        f"Accuracy      : {metrics['accuracy']:.3f}",
        "",
        "Per-class report:",
        classification_report_from_dict(report),
        "",
        "NOTE: the bundled sample dataset is tiny and synthetic. These",
        "numbers are development reference only and must NOT be quoted",
        "as real-world performance. See dataset/README.md.",
    ]
    return "\n".join(lines)


def classification_report_from_dict(report: dict) -> str:
    """Render the classification_report dict as an aligned table."""
    labels = [k for k in report if k not in ("accuracy", "macro avg", "weighted avg")]
    headers = ["precision", "recall", "f1-score", "support"]
    widths = [10, 8, 8, 8]
    out = [f"{'label'.ljust(max(len(l) for l in labels + ['label']))}  " + "  ".join(h.rjust(w) for h, w in zip(headers, widths))]

    def fmt_row(name, row):
        return (
            f"{name.ljust(max(len(l) for l in labels + ['label']))}  "
            + "  ".join(
                (f"{row[h]:.2f}" if h != "support" else f"{int(row[h])}").rjust(w)
                for h, w in zip(headers, widths)
            )
        )

    for label in labels:
        out.append(fmt_row(label, report[label]))
    for avg in ("macro avg", "weighted avg"):
        out.append(fmt_row(avg, report[avg]))
    return "\n".join(out)
