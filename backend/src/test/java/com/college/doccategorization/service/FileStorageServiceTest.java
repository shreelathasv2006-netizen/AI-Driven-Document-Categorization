package com.college.doccategorization.service;

import com.college.doccategorization.config.StorageProperties;
import com.college.doccategorization.exception.FileStorageException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.core.io.Resource;
import org.springframework.mock.web.MockMultipartFile;

import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Unit tests for the filesystem storage service: unique names, retrieval
 * and deletion, and path-traversal rejection.
 */
class FileStorageServiceTest {

    @TempDir
    Path tempDir;

    private FileStorageService storageService;
    private Path uploadsDir;

    @BeforeEach
    void setUp() {
        uploadsDir = tempDir.resolve("uploads");
        StorageProperties properties = new StorageProperties();
        properties.setRoot(tempDir.toString());
        properties.setUploads(uploadsDir.toString());
        storageService = new FileStorageService(properties);
        storageService.init();
    }

    @Test
    void initCreatesUploadsDirectory() {
        assertTrue(Files.isDirectory(uploadsDir));
    }

    @Test
    void storeWritesFileAndReturnsUniqueName() {
        byte[] content = "%PDF-1.4 stored".getBytes();
        MockMultipartFile file = new MockMultipartFile("file", "a.pdf", "application/pdf", content);

        String name1 = storageService.store(file, "pdf");
        String name2 = storageService.store(file, "pdf");

        assertNotEquals(name1, name2);
        assertTrue(name1.endsWith(".pdf"));
        assertArrayEquals(content, readFile(name1));
        assertArrayEquals(content, readFile(name2));
    }

    @Test
    void loadReturnsStoredContent() throws Exception {
        byte[] content = "%PDF-1.4 roundtrip".getBytes();
        MockMultipartFile file = new MockMultipartFile("file", "a.pdf", "application/pdf", content);
        String name = storageService.store(file, "pdf");

        Resource resource = storageService.load(name);
        assertTrue(resource.exists());
        try (java.io.InputStream in = resource.getInputStream()) {
            assertArrayEquals(content, in.readAllBytes());
        }
    }

    @Test
    void loadMissingFileThrows() {
        assertThrows(FileStorageException.class, () -> storageService.load("nonexistent.pdf"));
    }

    @Test
    void deleteRemovesFile() {
        MockMultipartFile file = new MockMultipartFile("file", "a.pdf", "application/pdf", "%PDF-1.4".getBytes());
        String name = storageService.store(file, "pdf");
        assertTrue(Files.exists(uploadsDir.resolve(name)));

        storageService.delete(name);
        assertFalse(Files.exists(uploadsDir.resolve(name)));
    }

    @Test
    void rejectsPathTraversalInStoredFilename() {
        assertThrows(FileStorageException.class, () -> storageService.load("../outside.pdf"));
        assertThrows(FileStorageException.class, () -> storageService.load("..\\outside.pdf"));
        assertThrows(FileStorageException.class, () -> storageService.delete("sub/dir/file.pdf"));
    }

    private byte[] readFile(String storedName) {
        try {
            return Files.readAllBytes(uploadsDir.resolve(storedName));
        } catch (Exception e) {
            throw new RuntimeException(e);
        }
    }
}
