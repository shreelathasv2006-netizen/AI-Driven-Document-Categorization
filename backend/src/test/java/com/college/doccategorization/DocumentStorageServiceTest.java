package com.college.doccategorization;

import com.college.doccategorization.config.StorageProperties;
import com.college.doccategorization.exception.DocumentNotFoundException;
import com.college.doccategorization.exception.StorageException;
import com.college.doccategorization.repository.DocumentRepository;
import com.college.doccategorization.service.DocumentStorageService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * Unit tests for DocumentStorageService.
 *
 * Focuses on:
 *   - Path traversal prevention
 *   - Missing file handling
 *   - Successful file resolution
 */
class DocumentStorageServiceTest {

    @TempDir
    Path tempDir;

    private DocumentRepository mockRepo;
    private DocumentStorageService service;

    @BeforeEach
    void setUp() {
        mockRepo = mock(DocumentRepository.class);

        StorageProperties props = new StorageProperties();
        props.setRoot(tempDir.toString());

        service = new DocumentStorageService(mockRepo, props);
    }

    // -------------------------------------------------------------------------
    // Path traversal prevention
    // -------------------------------------------------------------------------

    @Test
    @DisplayName("rejects path traversal with ../ sequences")
    void rejectsPathTraversal() {
        assertThatThrownBy(() -> service.resolveAndValidate("../../etc/passwd"))
                .isInstanceOf(StorageException.class)
                .hasMessageContaining("Path traversal");
    }

    @Test
    @DisplayName("rejects null file path")
    void rejectsNullPath() {
        assertThatThrownBy(() -> service.resolveAndValidate(null))
                .isInstanceOf(StorageException.class);
    }

    @Test
    @DisplayName("rejects blank file path")
    void rejectsBlankPath() {
        assertThatThrownBy(() -> service.resolveAndValidate("   "))
                .isInstanceOf(StorageException.class);
    }

    @Test
    @DisplayName("accepts a valid relative path inside storage root")
    void acceptsValidPath() throws IOException {
        Path file = tempDir.resolve("uploads").resolve("test.pdf");
        Files.createDirectories(file.getParent());
        Files.writeString(file, "dummy content");

        Path resolved = service.resolveAndValidate("uploads/test.pdf");
        assertThat(resolved).isEqualTo(file.toAbsolutePath().normalize());
    }

    // -------------------------------------------------------------------------
    // Document not found
    // -------------------------------------------------------------------------

    @Test
    @DisplayName("throws DocumentNotFoundException for unknown UUID")
    void throwsForUnknownUuid() {
        when(mockRepo.findByDocumentUuidAndDeletedFalse("unknown-uuid"))
                .thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.findDocument("unknown-uuid"))
                .isInstanceOf(DocumentNotFoundException.class)
                .hasMessageContaining("unknown-uuid");
    }

    // -------------------------------------------------------------------------
    // Resource loading
    // -------------------------------------------------------------------------

    @Test
    @DisplayName("throws StorageException when file is missing on disk")
    void throwsWhenFileIsMissing() {
        com.college.doccategorization.entity.Document doc =
                buildDocument("test-uuid", "uploads/missing.pdf");

        when(mockRepo.findByDocumentUuidAndDeletedFalse("test-uuid"))
                .thenReturn(Optional.of(doc));

        assertThatThrownBy(() -> service.loadAsResource("test-uuid"))
                .isInstanceOf(StorageException.class)
                .hasMessageContaining("File not found on storage");
    }

    // -------------------------------------------------------------------------
    // Helpers
    // -------------------------------------------------------------------------

    private com.college.doccategorization.entity.Document buildDocument(String uuid, String path) {
        com.college.doccategorization.entity.Document doc =
                new com.college.doccategorization.entity.Document();
        doc.setDocumentUuid(uuid);
        doc.setFilePath(path);
        doc.setOriginalFilename("test.pdf");
        doc.setStoredFilename(uuid + ".pdf");
        doc.setTitle("Test Document");
        doc.setMimeType("application/pdf");
        doc.setFileExtension("pdf");
        return doc;
    }
}
