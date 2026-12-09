"""
AI-Driven Document Categorization and Retrieval System
=======================================================
Python FastAPI AI Service – Entry Point

Environment variables used at runtime (see .env.example):
    OCR_LANGUAGE     - Tesseract language code (default: eng)
    OCR_DPI          - rasterization DPI for scanned PDF OCR (default: 200)
    TESSERACT_CMD    - optional full path to tesseract.exe
    MAX_UPLOAD_BYTES - maximum document upload size in bytes (default: 50 MB)
"""

from fastapi import FastAPI
from fastapi.middleware.cors import CORSMiddleware

from app.api.categorization import router as categorization_router
from app.api.extraction import router as extraction_router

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

# Classification: POST /api/v1/categorize
app.include_router(categorization_router, prefix="/api/v1")

# Document extraction: POST /api/v1/extract
app.include_router(extraction_router, prefix="/api/v1")


# ---------------------------------------------------------------------------
# Future routers will be registered here, for example:
#
#   from app.api import search
#   app.include_router(search.router, prefix="/api/v1/search")
# ---------------------------------------------------------------------------
