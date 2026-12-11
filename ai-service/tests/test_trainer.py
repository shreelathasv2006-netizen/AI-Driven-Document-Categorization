"""Tests for the document classification training pipeline."""

from __future__ import annotations

import pandas as pd
import pytest

from app.classification.trainer import (
    DatasetValidationError,
    build_pipeline,
    load_dataset,
    load_model,
    save_model,
    train,
)
from app.core.config import settings


EXPECTED_LABELS = {
    "circular",
    "exam_paper",
    "notice",
    "syllabus",
    "research_paper",
    "certificate",
    "timetable",
}


def make_csv(tmp_path, rows):
    """Write a small text/label CSV and return its path."""
    path = tmp_path / "documents.csv"
    pd.DataFrame(rows, columns=["text", "label"]).to_csv(path, index=False)
    return path


# ---------------------------------------------------------------------------
# Dataset validation
# ---------------------------------------------------------------------------

def test_load_dataset_rejects_missing_file(tmp_path):
    with pytest.raises(DatasetValidationError, match="not found"):
        load_dataset(tmp_path / "does_not_exist.csv")


def test_load_dataset_rejects_empty_file(tmp_path):
    path = tmp_path / "empty.csv"
    path.write_text("", encoding="utf-8")
    with pytest.raises(DatasetValidationError, match="empty"):
        load_dataset(path)


def test_load_dataset_rejects_missing_column(tmp_path):
    # Write a CSV that only has the 'text' column, no 'label' column
    path = tmp_path / "no_label.csv"
    path.write_text("text\nsome text here\n", encoding="utf-8")
    with pytest.raises(DatasetValidationError, match="missing required column"):
        load_dataset(path)


def test_load_dataset_rejects_missing_labels(tmp_path):
    path = tmp_path / "bad.csv"
    pd.DataFrame({"text": ["a", "b"], "label": ["x", None]}).to_csv(path, index=False)
    with pytest.raises(DatasetValidationError, match="missing values"):
        load_dataset(path)


def test_load_dataset_rejects_blank_text(tmp_path):
    # A text value with only a space: pandas reads it as NaN, so the
    # missing-values check catches it; a quote-only text would also
    # read as NaN. Assert either missing-value or blank-text error.
    path = make_csv(tmp_path, [(" ", "x"), ("hello", "y")])
    with pytest.raises(DatasetValidationError, match="missing values|blank text"):
        load_dataset(path)


def test_load_dataset_rejects_whitespace_only_text(tmp_path):
    # Quoted whitespace text survives the CSV read, so the blank-text
    # branch itself is exercised.
    path = tmp_path / "blank.csv"
    path.write_text(
        'text,label\n"   ",x\n"hello",y\n', encoding="utf-8"
    )
    with pytest.raises(DatasetValidationError, match="blank text"):
        load_dataset(path)


def test_load_dataset_rejects_uppercase_labels(tmp_path):
    path = make_csv(tmp_path, [("alpha text", "A"), ("beta text", "b")])
    with pytest.raises(DatasetValidationError, match="lowercase"):
        load_dataset(path)


def test_load_dataset_rejects_single_class(tmp_path):
    rows = [(f"document text number {i}", "only") for i in range(5)]
    path = make_csv(tmp_path, rows)
    with pytest.raises(DatasetValidationError, match="two distinct labels"):
        load_dataset(path)


def test_bundled_dataset_loads_and_is_valid():
    df = load_dataset(settings.dataset_path)
    assert list(df.columns) == ["text", "label"]
    assert len(df) > 0
    assert set(df["label"]) == EXPECTED_LABELS


# ---------------------------------------------------------------------------
# Training / persistence round trip
# ---------------------------------------------------------------------------

@pytest.fixture()
def toy_df():
    rows = []
    for label in ("circular", "notice", "syllabus", "exam_paper"):
        for i in range(8):
            rows.append((f"sample text for the {label} document variant {i}", label))
    return pd.DataFrame(rows, columns=["text", "label"])


def test_pipeline_structure():
    pipeline = build_pipeline()
    assert list(pipeline.named_steps.keys()) == ["tfidf", "clf"]
    assert hasattr(pipeline.named_steps["clf"], "predict")


def test_train_evaluate_save_load_predict_round_trip(tmp_path, toy_df):
    pipeline, metrics = train(toy_df, test_size=0.25)

    assert 0.0 <= metrics["accuracy"] <= 1.0
    assert metrics["train_records"] + metrics["test_records"] == len(toy_df)
    assert "classification_report" in metrics

    model_path = save_model(pipeline, tmp_path / "test_model.joblib")
    assert model_path.is_file()

    loaded = load_model(model_path)
    predictions = loaded.predict(["sample text for the circular document variant 99"])
    assert len(predictions) == 1
    assert predictions[0] in toy_df["label"].unique()

    probabilities = loaded.predict_proba(
        ["sample text for the circular document variant 99"]
    )
    assert probabilities.shape == (1, 4)


def test_load_model_missing_file(tmp_path):
    with pytest.raises(FileNotFoundError, match="Run 'python train.py' first"):
        load_model(tmp_path / "nope.joblib")
