"""Tests for the POST /api/v1/categorize endpoint."""

from __future__ import annotations

from fastapi.testclient import TestClient

from main import app

SUPPORTED_CATEGORIES = {
    "circular",
    "exam_paper",
    "notice",
    "syllabus",
    "research_paper",
    "certificate",
    "timetable",
}

client = TestClient(app)


def test_root_and_health_endpoints_preserved():
    response = client.get("/health")
    assert response.status_code == 200
    assert response.json()["status"] == "ok"

    response = client.get("/")
    assert response.status_code == 200
    assert response.json()["docs"] == "/docs"


def test_successful_classification():
    payload = {
        "text": (
            "This is to certify that the student is a bona fide student "
            "of this college, pursuing the Bachelor of Engineering "
            "programme. The certificate is issued on the request of the "
            "student for the purpose of applying for a scholarship."
        )
    }
    response = client.post("/api/v1/categorize", json=payload)

    assert response.status_code == 200
    body = response.json()

    assert body["predicted_category"] in SUPPORTED_CATEGORIES
    assert 0.0 <= body["confidence"] <= 1.0
    assert isinstance(body["probabilities"], dict)
    assert set(body["probabilities"].keys()) == SUPPORTED_CATEGORIES
    assert body["confidence"] == body["probabilities"][body["predicted_category"]]
    for value in body["probabilities"].values():
        assert 0.0 <= value <= 1.0
    # A multinomial probability distribution (small rounding tolerance)
    assert abs(sum(body["probabilities"].values()) - 1.0) < 0.01


def test_empty_text_returns_422():
    response = client.post("/api/v1/categorize", json={"text": ""})
    assert response.status_code == 422
    assert "detail" in response.json()


def test_whitespace_only_text_returns_422():
    response = client.post("/api/v1/categorize", json={"text": "   \n\t  "})
    assert response.status_code == 422
    assert "detail" in response.json()


def test_missing_text_field_returns_422():
    response = client.post("/api/v1/categorize", json={})
    assert response.status_code == 422


def test_response_structure_and_probability_types():
    payload = {
        "text": (
            "Semester examination timetable for the fifth semester. "
            "Monday morning session data mining, Tuesday operating systems."
        )
    }
    response = client.post("/api/v1/categorize", json=payload)

    assert response.status_code == 200
    body = response.json()

    assert set(body.keys()) == {"predicted_category", "confidence", "probabilities"}
    assert isinstance(body["predicted_category"], str)
    assert isinstance(body["confidence"], float)
    assert all(isinstance(k, str) for k in body["probabilities"])
    assert all(isinstance(v, float) for v in body["probabilities"].values())
    assert body["predicted_category"] == max(
        body["probabilities"], key=body["probabilities"].get
    )
