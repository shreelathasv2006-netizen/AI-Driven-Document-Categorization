-- =============================================================================
-- Flyway-style migration: V1__create_documents_table.sql
--
-- This file is a copy of database/schema/V1__create_documents_table.sql
-- formatted as a Flyway versioned migration.
--
-- To apply manually (without Flyway):
--   mysql -u <user> -p <database> < database/migrations/V1__create_documents_table.sql
--
-- To apply with Flyway CLI:
--   flyway -url=jdbc:mysql://localhost:3306/doc_categorization \
--          -user=<user> -password=<pass> migrate
-- =============================================================================

CREATE TABLE IF NOT EXISTS documents (
    id                  BIGINT          NOT NULL AUTO_INCREMENT,
    document_uuid       VARCHAR(36)     NOT NULL COMMENT 'Stable public UUID – exposed in URLs instead of numeric id',

    original_filename   VARCHAR(512)    NOT NULL COMMENT 'Original name as provided by the uploader',
    stored_filename     VARCHAR(512)    NOT NULL COMMENT 'Name under which the file is saved in storage (UUID-based)',
    file_path           VARCHAR(1024)   NOT NULL COMMENT 'Path relative to storage root, e.g. uploads/2024/01/abc.pdf',
    file_size_bytes     BIGINT          NOT NULL DEFAULT 0,
    mime_type           VARCHAR(128)    NOT NULL COMMENT 'e.g. application/pdf, image/jpeg',
    file_extension      VARCHAR(16)     NOT NULL COMMENT 'Lower-case extension without dot: pdf, docx, jpg',

    title               VARCHAR(512)    NOT NULL COMMENT 'Display title; defaults to original_filename if not provided',
    description         TEXT            NULL,
    department          VARCHAR(256)    NULL,
    academic_year       VARCHAR(16)     NULL,
    tags                TEXT            NULL     COMMENT 'Comma-separated keyword tags',

    uploaded_by_user_id BIGINT          NULL     COMMENT 'FK stub – Member 3 adds users table and FK constraint',
    category_id         BIGINT          NULL     COMMENT 'FK stub – Member 2 adds categories table and FK constraint',

    extracted_text      LONGTEXT        NULL,
    extraction_status   ENUM('PENDING','COMPLETED','FAILED','NOT_REQUIRED') NOT NULL DEFAULT 'PENDING',
    extraction_error    TEXT            NULL,

    ocr_text            LONGTEXT        NULL,
    ocr_status          ENUM('NOT_REQUIRED','PENDING','COMPLETED','FAILED') NOT NULL DEFAULT 'NOT_REQUIRED',
    ocr_error           TEXT            NULL,

    predicted_category  VARCHAR(256)    NULL     COMMENT 'Populated by Member 2 – ML categorisation',
    prediction_score    DECIMAL(5,4)    NULL,

    is_deleted          TINYINT(1)      NOT NULL DEFAULT 0,
    deleted_at          DATETIME        NULL,
    created_at          DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at          DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,

    CONSTRAINT pk_documents         PRIMARY KEY (id),
    CONSTRAINT uq_document_uuid     UNIQUE (document_uuid),
    CONSTRAINT uq_stored_filename   UNIQUE (stored_filename)
)
ENGINE = InnoDB
DEFAULT CHARSET = utf8mb4
COLLATE = utf8mb4_unicode_ci;

CREATE FULLTEXT INDEX ft_documents_search
    ON documents (title, description, extracted_text, ocr_text, tags, department);

CREATE INDEX idx_documents_extraction_status ON documents (extraction_status);
CREATE INDEX idx_documents_ocr_status        ON documents (ocr_status);
CREATE INDEX idx_documents_uploaded_by       ON documents (uploaded_by_user_id);
CREATE INDEX idx_documents_category          ON documents (category_id);
CREATE INDEX idx_documents_is_deleted        ON documents (is_deleted);
CREATE INDEX idx_documents_created_at        ON documents (created_at);
