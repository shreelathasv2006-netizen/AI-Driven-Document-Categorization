package com.college.doccategorization.service;

import com.college.doccategorization.config.StorageProperties;
import com.college.doccategorization.exception.FileStorageException;
import jakarta.annotation.PostConstruct;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.core.io.Resource;
import org.springframework.core.io.UrlResource;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;
import java.util.UUID;

/**
 * Stores uploaded documents in a dedicated uploads directory outside any
 * publicly served static folder, and resolves them back for download.
 *
 * Every stored file receives a unique server-side name, so client filenames
 * never reach the filesystem. Paths are validated against the canonical
 * uploads directory to block path traversal.
 */
@Service
public class FileStorageService {

    private static final Logger log = LoggerFactory.getLogger(FileStorageService.class);

    private final StorageProperties storageProperties;
    private Path uploadsDirectory;

    public FileStorageService(StorageProperties storageProperties) {
        this.storageProperties = storageProperties;
    }

    @PostConstruct
    public void init() {
        try {
            uploadsDirectory = Paths.get(storageProperties.getUploads()).toAbsolutePath().normalize();
            Files.createDirectories(uploadsDirectory);
            log.info("Document uploads directory initialised at {}", uploadsDirectory);
        } catch (IOException e) {
            throw new FileStorageException("Could not create the uploads directory.", e);
        }
    }

    /**
     * Stores the file under a unique generated name and returns the
     * generated stored filename.
     */
    public String store(MultipartFile file, String extension) {
        String storedFilename = UUID.randomUUID() + "." + extension;
        Path target = resolveSecure(storedFilename);
        try (InputStream in = file.getInputStream()) {
            Files.copy(in, target, StandardCopyOption.REPLACE_EXISTING);
        } catch (IOException e) {
            throw new FileStorageException("Failed to write the uploaded file to storage.", e);
        }
        return storedFilename;
    }

    /** Loads a stored file as a Resource for downloading. */
    public Resource load(String storedFilename) {
        Path path = resolveSecure(storedFilename);
        if (!Files.exists(path)) {
            throw new FileStorageException("The stored file is missing from the server.", null);
        }
        try {
            return new UrlResource(path.toUri());
        } catch (IOException e) {
            throw new FileStorageException("The stored file could not be opened.", e);
        }
    }

    /** Removes a stored file. A missing file is not an error. */
    public void delete(String storedFilename) {
        try {
            Files.deleteIfExists(resolveSecure(storedFilename));
        } catch (IOException e) {
            throw new FileStorageException("Failed to delete the stored file.", e);
        }
    }

    /**
     * Resolves a stored filename inside the uploads directory and verifies
     * that the canonical result stays inside it, preventing traversal.
     */
    private Path resolveSecure(String storedFilename) {
        if (storedFilename == null || storedFilename.contains("/") || storedFilename.contains("\\")
                || storedFilename.contains("..")) {
            throw new FileStorageException("Illegal storage path requested.", null);
        }
        Path resolved = uploadsDirectory.resolve(storedFilename).normalize();
        if (!resolved.startsWith(uploadsDirectory)) {
            throw new FileStorageException("Illegal storage path requested.", null);
        }
        return resolved;
    }
}
