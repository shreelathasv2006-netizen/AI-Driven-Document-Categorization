# Dataset – Document Classification

## Purpose

This directory holds the labelled text dataset used to train and evaluate the
document classification model of the AI service.

> **Important:** `documents.csv` currently contains a small set of synthetic
> sample records written for development and testing only. It is **not** a
> real-world dataset. Model metrics produced from this file must never be
> quoted as real-world accuracy. Replace it with real labelled college
> documents before any serious evaluation or deployment.

## File Format

- File: `documents.csv`
- Encoding: **UTF-8**
- Two columns with a header row:

| Column  | Description                                          |
|---------|------------------------------------------------------|
| `text`  | Extracted plain text of one document (one row = one document) |
| `label` | Category of the document (lowercase, see list below) |

- Fields containing commas or quotes are wrapped in double quotes, with
  internal double quotes escaped per standard CSV rules (RFC 4180).
- Load with pandas:

```python
import pandas as pd
df = pd.read_csv("dataset/documents.csv")
```

## Category Labels

| Label            | Meaning |
|------------------|---------|
| `circular`       | Official circulars issued by the college, university or registrar |
| `exam_paper`      | Question papers: sections, marks, question lists |
| `notice`         | Notices about events, deadlines, library, placement, etc. |
| `syllabus`       | Course syllabi: units, modules, textbooks, course outcomes |
| `research_paper` | Research articles, abstracts, studies, theses excerpts |
| `certificate`    | Bonafide, internship, merit, participation certificates |
| `timetable`      | Class, examination and department timetables / schedules |

Labels are lowercase and must match exactly. Do not introduce new labels
without coordinating with the backend's categories table, otherwise the
trained model will not match the categories exposed by the system.

## How to Add Real Labelled Documents

1. Collect real college documents (PDFs/images) and extract their text using
   the system's own extraction/OCR pipeline so the training data matches what
   the model will see in production.
2. Clean up extraction noise (garbled characters, page numbers, headers/
   footers) but keep natural document language.
3. **Anonymize before committing**: remove or replace all personal data —
   student names, register numbers, staff names, phone numbers, email
   addresses, signatures. Use generic placeholders where needed.
4. Add one row per document: paste the full extracted text into the `text`
   column and the correct category into the `label` column.
5. Keep the classes reasonably balanced. As a rule of thumb, aim for at
   least 30–50 documents per category before retraining; more is better.
6. Save as UTF-8 and re-validate (see below).

## Validating the Dataset

Quick check that the file loads and the labels are as expected:

```python
import pandas as pd

df = pd.read_csv("dataset/documents.csv")
assert list(df.columns) == ["text", "label"]
assert df[["text", "label"]].notna().all().all()
assert df["text"].str.strip().ne("").all()
assert df["label"].str.islower().all()

print(df["label"].value_counts())
```

Expected output is a non-zero count for each of the seven category labels.

## Data Governance

- Do not commit documents containing personal or sensitive information.
- Do not commit copyrighted material (e.g. full published research papers).
  Short excerpts with proper attribution are acceptable for internal research
  use where permitted.
- Keep a note of the source of each real document batch (a `SOURCES.md`
  file can be added when real data starts arriving).
- Large real datasets should eventually be tracked with Git LFS or DVC
  rather than plain Git.
