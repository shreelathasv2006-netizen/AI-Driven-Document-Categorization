-- =============================================================================
-- AI-Driven Document Categorization and Retrieval System
-- Schema: V1 — documents table
--
-- This is the proposed shared database contract for the documents table.
-- All other members should review this schema before implementing features
-- that read from or write to it.
--
-- Design notes:
--   * uploaded_by_user_id  – nullable stub; Member 3 (auth) adds the users
--                            table and can apply a FK constraint then.
--   * category_id          – nullable stub; Member 2 (categorisation) adds
--                            the categories table and applies its FK then.
--   * extracted_text       – LONGTEXT; holds PDFBox/POI output or OCR output.
--   * extraction_status    – tracks local text-extraction pipeline state.
--   * ocr_status           – tracks Google Vision OCR pipeline state.
--   * file_path            – path relative to storage root; never absolute so
--                            the root can move without a data migration.
--   * is_deleted           – soft-delete flag; rows are never hard-deleted so
--                            audit trails remain intact.
-- =============================================================================

CREATE TABLE IF NOT EXISTS documents (

    -- ------------------------------------------------------------------
    -- Identity
    -- ------------------------------------------------------------------
    id                  BIGINT          NOT NULL AUTO_INCREMENT,
    document_uuid       VARCHAR(36)     NOT NULL COMMENT 'Stable public UUID – exposed in URLs instead of numeric id',

    -- ------------------------------------------------------------------
    -- File metadata (populated at upload time)
    -- ------------------------------------------------------------------
    original_filename   VARCHAR(512)    NOT NULL COMMENT 'Original name as provided by the uploader',
    stored_filename     VARCHAR(512)    NOT NULL COMMENT 'Name under which the file is saved in storage (UUID-based)',
    file_path           VARCHAR(1024)   NOT NULL COMMENT 'Path relative to storage root, e.g. uploads/2024/01/abc.pdf',
    file_size_bytes     BIGINT          NOT NULL DEFAULT 0,
    mime_type           VARCHAR(128)    NOT NULL COMMENT 'e.g. application/pdf, image/jpeg, application/vnd.openxmlformats-officedocument.wordprocessingml.document',
    file_extension      VARCHAR(16)     NOT NULL COMMENT 'Lower-case extension without dot, e.g. pdf, docx, jpg',

    -- ------------------------------------------------------------------
    -- Descriptive metadata (can be provided by uploader or auto-detected)
    -- ------------------------------------------------------------------
    title               VARCHAR(512)    NOT NULL COMMENT 'Display title; defaults to original_filename if not provided',
    description         TEXT            NULL     COMMENT 'Optional free-text description',
    department          VARCHAR(256)    NULL     COMMENT 'College department, e.g. Computer Science, Administration',
    academic_year       VARCHAR(16)     NULL     COMMENT 'Academic year string, e.g. 2023-24',
    tags                TEXT            NULL     COMMENT 'Comma-separated keyword tags for lightweight tagging without a join table',

    -- ------------------------------------------------------------------
    -- Cross-member FK stubs (nullable – tables do not exist yet)
    -- ------------------------------------------------------------------
    uploaded_by_user_id BIGINT          NULL     COMMENT 'FK to users.id – set by Member 3 (auth) once the users table exists',
    category_id         BIGINT          NULL     COMMENT 'FK to categories.id – set by Member 2 (categorisation) once the categories table exists',

    -- ------------------------------------------------------------------
    -- Text extraction (Member 4 – PDFBox / POI)
    -- ------------------------------------------------------------------
    extracted_text      LONGTEXT        NULL     COMMENT 'Full text extracted by PDFBox (PDF) or Apache POI (DOCX)',
    extraction_status   ENUM(
                            'PENDING',
                            'COMPLETED',
                            'FAILED',
                            'NOT_REQUIRED'
                        )               NOT NULL DEFAULT 'PENDING'
                        COMMENT 'State of the local text-extraction pipeline',
    extraction_error    TEXT            NULL     COMMENT 'Error message if extraction_status = FAILED',

    -- ------------------------------------------------------------------
    -- OCR (Member 4 – Google Cloud Vision)
    -- ------------------------------------------------------------------
    ocr_text            LONGTEXT        NULL     COMMENT 'Text returned by Google Cloud Vision OCR (scanned docs / images)',
    ocr_status          ENUM(
                            'NOT_REQUIRED',
                            'PENDING',
                            'COMPLETED',
                            'FAILED'
                        )               NOT NULL DEFAULT 'NOT_REQUIRED'
                        COMMENT 'State of the Google Vision OCR pipeline',
    ocr_error           TEXT            NULL     COMMENT 'Error message if ocr_status = FAILED',

    -- ------------------------------------------------------------------
    -- AI categorisation hook (Member 2 – will populate these columns)
    -- ------------------------------------------------------------------
    predicted_category  VARCHAR(256)    NULL     COMMENT 'Category label predicted by the ML model',
    prediction_score    DECIMAL(5,4)    NULL     COMMENT 'Confidence score from 0.0000 to 1.0000',

    -- ------------------------------------------------------------------
    -- Lifecycle
    -- ------------------------------------------------------------------
    is_deleted          TINYINT(1)      NOT NULL DEFAULT 0  COMMENT 'Soft-delete flag; 1 = deleted',
    deleted_at          DATETIME        NULL,
    created_at          DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at          DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,

    -- ------------------------------------------------------------------
    -- Constraints
    -- ------------------------------------------------------------------
    CONSTRAINT pk_documents             PRIMARY KEY (id),
    CONSTRAINT uq_document_uuid         UNIQUE      (document_uuid),
    CONSTRAINT uq_stored_filename       UNIQUE      (stored_filename)
)
ENGINE = InnoDB
DEFAULT CHARSET = utf8mb4
COLLATE = utf8mb4_unicode_ci
COMMENT = 'Central document registry. Cross-member FK stubs (uploaded_by_user_id, category_id) are intentionally left without FK constraints until the referenced tables exist.';

-- =============================================================================
-- Indexes
-- =============================================================================

-- Full-text index across all searchable text columns (Member 4 – search)
CREATE FULLTEXT INDEX ft_documents_search
    ON documents (title, description, extracted_text, ocr_text, tags, department);

-- Status queries (admin dashboard, extraction queue polling)
CREATE INDEX idx_documents_extraction_status ON documents (extraction_status);
CREATE INDEX idx_documents_ocr_status        ON documents (ocr_status);

-- Cross-member FK stub indexes (ready for FK constraints later)
CREATE INDEX idx_documents_uploaded_by ON documents (uploaded_by_user_id);
CREATE INDEX idx_documents_category    ON documents (category_id);

-- Soft-delete + timestamp queries
CREATE INDEX idx_documents_is_deleted  ON documents (is_deleted);
CREATE INDEX idx_documents_created_at  ON documents (created_at);
