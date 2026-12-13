
"""
AI-Driven Document Categorization and Retrieval System
=======================================================
Python FastAPI AI Service – Entry Point

Provides:
    - AI/ML document categorization
    - Document text extraction
    - Tesseract OCR
"""

from fastapi import FastAPI
from fastapi.middleware.cors import CORSMiddleware

from app.api import ocr as ocr_router
from app.api.categorization import router as categorization_router
from app.api.extraction import router as extraction_router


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


# CORS
app.add_middleware(
    CORSMiddleware,
    allow_origins=["http://localhost:8080", "http://localhost:3000"],
    allow_credentials=True,
    allow_methods=["*"],
    allow_headers=["*"],
)


# Health check
@app.get("/health", tags=["Health"])
async def health_check() -> dict:
    return {"status": "ok", "service": "ai-document-categorization"}


# Root
@app.get("/", tags=["Root"])
async def root() -> dict:
    return {
        "message": "AI Document Categorization Service",
        "docs": "/docs",
        "health": "/health",
    }


# Member 3: AI/ML categorization and extraction
app.include_router(categorization_router, prefix="/api/v1")
app.include_router(extraction_router, prefix="/api/v1")


# Member 4: Tesseract OCR
app.include_router(ocr_router.router)
