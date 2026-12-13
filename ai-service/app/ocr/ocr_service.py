"""
OCR service: converts document bytes to text using Google Cloud Vision.

Supported inputs:
  - JPEG / JPG images
  - PNG images
  - PDF files (rendered page-by-page via document_text_detection)

The Vision API is called with DOCUMENT_TEXT_DETECTION for best accuracy
on structured documents such as academic papers, circulars, and forms.
"""

import logging
from typing import Optional

logger = logging.getLogger(__name__)

# Maximum file size accepted by this service (20 MB)
MAX_FILE_SIZE_BYTES = 20 * 1024 * 1024

# Language hint passed to the Vision API (overridden by settings.ocr_language)
DEFAULT_LANGUAGE_HINT = "en"


class OcrResult:
    """Value object returned by OcrService.extract_text()."""

    def __init__(
        self,
        text: Optional[str],
        status: str,           # "success" | "empty" | "error"
        error: Optional[str] = None,
        page_count: Optional[int] = None,
    ):
        self.text       = text
        self.status     = status
        self.error      = error
        self.page_count = page_count


class OcrService:
    """
    Wraps the Google Cloud Vision API for text extraction.

    The Vision client is injected so tests can pass a mock without touching
    the real API.
    """

    def __init__(self, vision_client=None, language_hint: str = DEFAULT_LANGUAGE_HINT):
        """
        Parameters
        ----------
        vision_client : google.cloud.vision.ImageAnnotatorClient or mock
            If None, the real client from vision_client.get_vision_client()
            is used on the first call.
        language_hint : str
            BCP-47 language hint, e.g. "en".
        """
        self._client       = vision_client
        self.language_hint = language_hint

    # -------------------------------------------------------------------------
    # Public API
    # -------------------------------------------------------------------------

    def extract_text(
        self,
        file_bytes: bytes,
        mime_type: str,
        filename: str = "",
    ) -> OcrResult:
        """
        Extracts text from the provided bytes using Google Cloud Vision.

        Parameters
        ----------
        file_bytes : bytes
            Raw bytes of the document or image.
        mime_type  : str
            MIME type, e.g. "image/jpeg", "image/png", "application/pdf".
        filename   : str
            Original filename; used only for log messages.

        Returns
        -------
        OcrResult with status "success", "empty", or "error".
        """
        if not file_bytes:
            return OcrResult(text=None, status="error", error="Empty file bytes provided")

        if len(file_bytes) > MAX_FILE_SIZE_BYTES:
            return OcrResult(
                text=None,
                status="error",
                error=f"File exceeds maximum size of {MAX_FILE_SIZE_BYTES // (1024*1024)} MB",
            )

        client = self._get_client()
        if client is None:
            return OcrResult(
                text=None,
                status="error",
                error="Google Vision client could not be initialised. "
                      "Check GOOGLE_APPLICATION_CREDENTIALS.",
            )

        try:
            if mime_type == "application/pdf":
                return self._extract_from_pdf(client, file_bytes, filename)
            else:
                return self._extract_from_image(client, file_bytes, filename)

        except Exception as e:
            logger.exception("Vision API call failed for '%s': %s", filename, e)
            return OcrResult(text=None, status="error", error=str(e))

    # -------------------------------------------------------------------------
    # Private helpers
    # -------------------------------------------------------------------------

    def _get_client(self):
        if self._client is not None:
            return self._client
        try:
            from app.ocr.vision_client import get_vision_client
            self._client = get_vision_client()
            return self._client
        except RuntimeError as e:
            logger.error("Vision client init failed: %s", e)
            return None

    def _extract_from_image(self, client, image_bytes: bytes, filename: str) -> OcrResult:
        """Single-image extraction using DOCUMENT_TEXT_DETECTION."""
        try:
            from google.cloud import vision as _vision  # type: ignore
        except ImportError:
            # Library not installed — build the request objects from the client's
            # own module reference so mocks (which don't need the real library) work.
            _vision = None

        try:
            if _vision is not None:
                image    = _vision.Image(content=image_bytes)
                context  = _vision.ImageContext(language_hints=[self.language_hint])
            else:
                # Build objects via the mock client's module or use plain dicts
                # (MagicMock accepts any attribute access, so this path is for mocks only)
                image    = type('Image', (), {'content': image_bytes})()
                context  = type('ImageContext', (), {'language_hints': [self.language_hint]})()

            response = client.document_text_detection(image=image, image_context=context)

            if response.error.message:
                logger.warning("Vision API error for '%s': %s", filename, response.error.message)
                return OcrResult(text=None, status="error", error=response.error.message)

            full_text = response.full_text_annotation.text
            if not full_text or not full_text.strip():
                logger.debug("No text detected in image '%s'", filename)
                return OcrResult(text=None, status="empty")

            logger.debug("Extracted %d chars from image '%s'", len(full_text), filename)
            return OcrResult(text=full_text.strip(), status="success")

        except Exception as e:
            if "google-cloud-vision" in str(e) or "No module" in str(e):
                return OcrResult(text=None, status="error",
                                 error="google-cloud-vision library not installed")
            logger.exception("Vision API image call failed for '%s': %s", filename, e)
            return OcrResult(text=None, status="error", error=str(e))

    def _extract_from_pdf(self, client, pdf_bytes: bytes, filename: str) -> OcrResult:
        """
        PDF OCR using Vision API's DOCUMENT_TEXT_DETECTION on the raw PDF bytes.

        The Vision API accepts PDFs directly (up to 5 pages in synchronous mode).
        For longer documents the caller should split pages first.
        """
        try:
            from google.cloud import vision  # type: ignore
        except ImportError:
            return OcrResult(text=None, status="error",
                             error="google-cloud-vision library not installed")

        input_config = vision.InputConfig(
            content=pdf_bytes,
            mime_type="application/pdf",
        )
        feature    = vision.Feature(type_=vision.Feature.Type.DOCUMENT_TEXT_DETECTION)
        request    = vision.AnnotateFileRequest(
            input_config=input_config,
            features=[feature],
            image_context=vision.ImageContext(language_hints=[self.language_hint]),
        )

        response = client.batch_annotate_files(requests=[request])

        all_text   = []
        page_count = 0

        for file_response in response.responses:
            for page_response in file_response.responses:
                page_count += 1
                if page_response.error.message:
                    logger.warning(
                        "Vision API page error for '%s' page %d: %s",
                        filename, page_count, page_response.error.message,
                    )
                    continue
                text = page_response.full_text_annotation.text
                if text:
                    all_text.append(text)

        combined = "\n\n".join(all_text).strip()
        if not combined:
            return OcrResult(text=None, status="empty", page_count=page_count)

        logger.debug(
            "PDF OCR for '%s': %d chars across %d pages", filename, len(combined), page_count
        )
        return OcrResult(text=combined, status="success", page_count=page_count)
