# Classification Module

Scikit-learn based document classifier: `TfidfVectorizer` → `LogisticRegression`
wrapped in a scikit-learn `Pipeline`, trained from the labelled dataset and
persisted with joblib.

## Files

| File | Purpose |
|---|---|
| `trainer.py` | Dataset loading + validation, pipeline construction, training, evaluation, save/load |
| `train.py` (project root) | CLI entry point for training |

The trained artifact is written to `models/document_classifier.joblib`
(kept out of version control via `.gitignore`; only `.gitkeep` is committed).

## Running Training

From the `ai-service` directory, with the virtual environment activated:

```bash
python train.py
```

Useful options:

```bash
# Custom dataset location
python train.py --dataset path/to/documents.csv

# Custom output directory
python train.py --model-dir path/to/models

# Different hold-out size for the development evaluation
python train.py --test-size 0.2
```

Environment overrides (also used by the future API service):

| Variable | Default | Purpose |
|---|---|---|
| `AI_DATASET_PATH` | `dataset/documents.csv` | Dataset CSV location |
| `AI_MODEL_DIR` | `models/` | Model output directory |
| `AI_MODEL_FILENAME` | `document_classifier.joblib` | Saved pipeline filename |

## What Training Does

1. Loads and validates `dataset/documents.csv` (columns, blanks, lowercase
   labels, at least two classes).
2. Splits the data stratified by label (75/25 by default) and trains an
   evaluation pipeline to print a development classification report.
3. Refits the pipeline on the **full** dataset.
4. Saves the fitted pipeline with joblib for inference.

## Programmatic Use

```python
from app.classification.trainer import load_dataset, load_model, train

df = load_dataset()          # validated DataFrame
pipeline, metrics = train(df)
model = load_model()         # later: joblib-loaded pipeline
prediction = model.predict(["Semester exam timetable ..."])
```

## Model Details

- **Features:** TF-IDF over unigrams and bigrams, English stopwords removed,
  sublinear term frequency.
- **Classifier:** `LogisticRegression` (L2, `class_weight="balanced"` for
  label imbalance robustness).
- Hyperparameters are deliberately simple; tune once a real dataset is in
  place (e.g. via `GridSearchCV` over `C`, `ngram_range`, `min_df`).

## Disclaimer

The bundled sample dataset is tiny and synthetic. Evaluation metrics printed
during training are development reference only and must never be presented as
real-world accuracy. Replace the dataset with real labelled college documents
(see `dataset/README.md`) and retrain before any meaningful evaluation.

## Tests

From the `ai-service` directory:

```bash
pytest tests/ -v
```

`tests/test_trainer.py` covers dataset validation failures, a training +
save + load + predict round trip, and loading of the bundled dataset.
