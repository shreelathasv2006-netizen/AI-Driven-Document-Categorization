package com.college.doccategorization.service;

import com.college.doccategorization.config.StorageProperties;
import com.college.doccategorization.entity.Document;
import com.college.doccategorization.exception.DocumentNotFoundException;
import com.college.doccategorization.exception.StorageException;
import com.college.doccategorization.repository.DocumentRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.core.io.Resource;
import org.springframework.core.io.UrlResource;
import org.springframework.stereotype.Service;

import java.net.MalformedURLException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;

/**
 * Resolves stored document files for the view and download endpoints.
 *
 * <h3>Security</h3>
 * <p>All path resolution goes through {@link #resolveAndValidate}, which
 * normalises the path and verifies that it stays within the configured
 * storage root. Any path that escapes the root (e.g. {@code ../../etc/passwd})
 * is rejected with a {@link StorageException}.</p>
 */
@Service
public class DocumentStorageService {

    private static final Logger log = LoggerFactory.getLogger(DocumentStorageService.class);

    private final DocumentRepository documentRepository;
    private final Path storageRoot;

    public DocumentStorageService(DocumentRepository documentRepository,
                                  StorageProperties storageProperties) {
        this.documentRepository = documentRepository;
        this.storageRoot        = Paths.get(storageProperties.getRoot()).toAbsolutePath().normalize();
    }

    // -------------------------------------------------------------------------
    // Public API
    // -------------------------------------------------------------------------

    /**
     * Returns a {@link Resource} for the given document UUID, suitable for
     * streaming in an HTTP response.
     *
     * @param documentUuid public UUID of the document
     * @return a readable Spring {@link Resource}
     * @throws DocumentNotFoundException if the document does not exist in the DB
     * @throws StorageException          if the file is missing on disk or the path
     *                                   would escape the storage root
     */
    public Resource loadAsResource(String documentUuid) {
        Document document = findDocument(documentUuid);
        return loadFile(document);
    }

    /**
     * Returns the {@link Document} entity for use by view/download controllers
     * when they need metadata alongside the file bytes.
     */
    public Document findDocument(String documentUuid) {
        return documentRepository.findByDocumentUuidAndDeletedFalse(documentUuid)
                .orElseThrow(() -> new DocumentNotFoundException(documentUuid));
    }

    // -------------------------------------------------------------------------
    // Private helpers
    // -------------------------------------------------------------------------

    private Resource loadFile(Document document) {
        Path filePath = resolveAndValidate(document.getFilePath());

        if (!Files.exists(filePath)) {
            throw new StorageException(
                    "File not found on storage for document: " + document.getDocumentUuid());
        }
        if (!Files.isReadable(filePath)) {
            throw new StorageException(
                    "File is not readable for document: " + document.getDocumentUuid());
        }

        try {
            Resource resource = new UrlResource(filePath.toUri());
            if (!resource.exists() || !resource.isReadable()) {
                throw new StorageException(
                        "Could not read file for document: " + document.getDocumentUuid());
            }
            return resource;
        } catch (MalformedURLException e) {
            throw new StorageException(
                    "Malformed file URL for document: " + document.getDocumentUuid(), e);
        }
    }

    /**
     * Resolves a relative file path against the storage root and verifies
     * that the result does not escape the root directory.
     *
     * <p>Package-visible for unit testing. Called internally by
     * {@link #loadFile(Document)}.</p>
     *
     * @param relativePath path stored in the database (must be relative)
     * @return absolute, normalised path guaranteed to be inside the storage root
     * @throws StorageException if the resolved path is outside the root
     */
    public Path resolveAndValidate(String relativePath) {
        if (relativePath == null || relativePath.isBlank()) {
            throw new StorageException("Document has no file path recorded");
        }

        Path resolved = storageRoot.resolve(relativePath).normalize();

        if (!resolved.startsWith(storageRoot)) {
            log.warn("Path traversal attempt detected: '{}'", relativePath);
            throw new StorageException(
                    "Path traversal detected — access denied for path: " + relativePath);
        }

        return resolved;
    }
}
