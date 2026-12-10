-- =============================================================================
-- AI-Driven Document Categorization and Retrieval System
-- Member 2: Document Upload and Storage
-- Table: documents
--
-- Run once against the doc_categorization database:
--   mysql -u docapp -p doc_categorization < 001_documents.sql
-- (Spring can also create the table automatically via ddl-auto=update.)
-- =============================================================================

CREATE TABLE IF NOT EXISTS documents (
    id                BIGINT       NOT NULL AUTO_INCREMENT,
    original_filename VARCHAR(255) NOT NULL,
    stored_filename   VARCHAR(255) NOT NULL,
    file_type         VARCHAR(100) NOT NULL,
    file_extension    VARCHAR(20)  NOT NULL,
    file_size         BIGINT       NOT NULL,
    file_path         VARCHAR(500) NOT NULL,
    upload_date       DATETIME     NOT NULL,
    PRIMARY KEY (id),
    UNIQUE KEY uk_documents_stored_filename (stored_filename)
) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4;

-- Index for common listing ordered by newest first.
CREATE INDEX idx_documents_upload_date ON documents (upload_date);
