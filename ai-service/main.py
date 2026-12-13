"""
AI-Driven Document Categorization and Retrieval System
=======================================================
Python FastAPI AI Service – Entry Point

Status: Initial scaffold. No business logic implemented yet.

To start the development server:
    uvicorn main:app --reload --host 0.0.0.0 --port 8000

Environment variables required at runtime (see .env.example):
    GOOGLE_CLOUD_PROJECT
    GOOGLE_APPLICATION_CREDENTIALS
    OCR_PROVIDER
    OCR_LANGUAGE
"""

from fastapi import FastAPI
from fastapi.middleware.cors import CORSMiddleware

# ---------------------------------------------------------------------------
# Application instance
# ---------------------------------------------------------------------------
app = FastAPI(
    title="AI Document Categorization Service",
    description=(
        "Provides AI/ML-powered document classification, text extraction, "
        "and OCR capabilities for the College Document Categorization system."
    ),
    version="0.1.0",
    docs_url="/docs",
    redoc_url="/redoc",
)

# ---------------------------------------------------------------------------
# CORS – restrict origins in production via environment configuration
# ---------------------------------------------------------------------------
app.add_middleware(
    CORSMiddleware,
    allow_origins=["http://localhost:8080"],  # Spring Boot default; update as needed
    allow_credentials=True,
    allow_methods=["*"],
    allow_headers=["*"],
)


# ---------------------------------------------------------------------------
# Health check
# ---------------------------------------------------------------------------
@app.get("/health", tags=["Health"])
async def health_check() -> dict:
    """Returns service liveness status."""
    return {"status": "ok", "service": "ai-document-categorization"}


# ---------------------------------------------------------------------------
# Root
# ---------------------------------------------------------------------------
@app.get("/", tags=["Root"])
async def root() -> dict:
    """Service root – points to API documentation."""
    return {
        "message": "AI Document Categorization Service",
        "docs": "/docs",
        "health": "/health",
    }


# ---------------------------------------------------------------------------
# Routers
# ---------------------------------------------------------------------------
from app.api import ocr as ocr_router  # noqa: E402

app.include_router(ocr_router.router)

# Future routers (Member 2 – categorisation, etc.):
#   from app.api import categorization, extraction
#   app.include_router(categorization.router, prefix="/api/v1/categorize")
#   app.include_router(extraction.router,     prefix="/api/v1/extract")
# ---------------------------------------------------------------------------
