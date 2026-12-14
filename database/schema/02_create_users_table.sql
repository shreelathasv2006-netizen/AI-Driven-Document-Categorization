-- =============================================================================
-- AI-Driven Document Categorization and Retrieval System
-- Database Schema – Step 02: Create Users Table
-- (Member 1 – User Authentication Module)
-- =============================================================================

USE ai_document_categorization;

CREATE TABLE IF NOT EXISTS users (
    id            BIGINT          NOT NULL AUTO_INCREMENT,
    full_name     VARCHAR(100)    NOT NULL,
    username      VARCHAR(50)     NOT NULL,
    email         VARCHAR(100)    NOT NULL,
    password      VARCHAR(255)    NULL        COMMENT 'BCrypt hash; NULL for Google-only accounts',
    auth_provider ENUM('LOCAL','GOOGLE') NOT NULL DEFAULT 'LOCAL',
    provider_id   VARCHAR(255)    NULL        COMMENT 'Google subject ID for OAuth accounts',
    role          ENUM('USER','ADMIN') NOT NULL DEFAULT 'USER',
    created_at    DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP,

    PRIMARY KEY (id),
    UNIQUE KEY uq_users_email    (email),
    UNIQUE KEY uq_users_username (username),
    INDEX       idx_users_provider_id (provider_id)
) ENGINE=InnoDB
  DEFAULT CHARSET=utf8mb4
  COLLATE=utf8mb4_unicode_ci
  COMMENT='User accounts – supports local and Google OAuth login';
