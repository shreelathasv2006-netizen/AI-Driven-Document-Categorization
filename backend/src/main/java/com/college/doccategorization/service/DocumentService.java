package com.college.doccategorization.service;

import com.college.doccategorization.dto.DocumentResponse;
import com.college.doccategorization.dto.UploadResponse;
import com.college.doccategorization.entity.Document;
import com.college.doccategorization.exception.DocumentNotFoundException;
import com.college.doccategorization.exception.InvalidFileException;
import com.college.doccategorization.repository.DocumentRepository;
import com.college.doccategorization.util.FileValidationUtil;
import org.springframework.core.io.Resource;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * Orchestrates validation, storage and persistence of documents.
 */
@Service
public class DocumentService {

    private final DocumentRepository documentRepository;
    private final FileStorageService fileStorageService;
    private final FileValidationUtil fileValidationUtil;

    public DocumentService(DocumentRepository documentRepository,
                           FileStorageService fileStorageService,
                           FileValidationUtil fileValidationUtil) {
        this.documentRepository = documentRepository;
        this.fileStorageService = fileStorageService;
        this.fileValidationUtil = fileValidationUtil;
    }

    /**
     * Validates, stores and persists a single document.
     */
    @Transactional
    public DocumentResponse upload(MultipartFile file) {
        String extension = fileValidationUtil.validate(file);
        String originalFilename = fileValidationUtil.sanitiseFilename(file.getOriginalFilename());
        String storedFilename = fileStorageService.store(file, extension);

        Document document = new Document();
        document.setOriginalFilename(originalFilename);
        document.setStoredFilename(storedFilename);
        document.setFileType(extensionToMime(extension));
        document.setFileExtension(extension);
        document.setFileSize(file.getSize());
        document.setFilePath(storedFilename);
        document.setUploadDate(LocalDateTime.now());

        Document saved = documentRepository.save(document);
        return DocumentResponse.from(saved);
    }

    /**
     * Uploads several documents. Valid files are stored; each rejected file
     * is reported with the reason instead of aborting the whole batch.
     */
    @Transactional
    public UploadResponse uploadMultiple(MultipartFile[] files) {
        if (files == null || files.length == 0) {
            throw new InvalidFileException("No files were selected for upload.");
        }
        List<DocumentResponse> saved = new ArrayList<>();
        List<UploadResponse.FailedFile> failed = new ArrayList<>();
        for (MultipartFile file : files) {
            try {
                saved.add(upload(file));
            } catch (InvalidFileException e) {
                String name = file.getOriginalFilename();
                failed.add(new UploadResponse.FailedFile(
                        name == null ? "(unnamed)" : name, e.getMessage()));
            }
        }
        return UploadResponse.multiple(saved, failed);
    }

    @Transactional(readOnly = true)
    public List<DocumentResponse> getAll() {
        return documentRepository.findAll().stream()
                .map(DocumentResponse::from)
                .toList();
    }

    @Transactional(readOnly = true)
    public DocumentResponse getById(Long id) {
        return DocumentResponse.from(requireDocument(id));
    }

    /** Loads the stored file for download. */
    @Transactional(readOnly = true)
    public StoredFile download(Long id) {
        Document document = requireDocument(id);
        Resource resource = fileStorageService.load(document.getStoredFilename());
        return new StoredFile(resource, document.getOriginalFilename());
    }

    /**
     * Deletes the stored file and its database record.
     */
    @Transactional
    public void delete(Long id) {
        Document document = requireDocument(id);
        fileStorageService.delete(document.getStoredFilename());
        documentRepository.delete(document);
    }

    private Document requireDocument(Long id) {
        return documentRepository.findById(id)
                .orElseThrow(() -> new DocumentNotFoundException(id));
    }

    private String extensionToMime(String extension) {
        return Map.of(
                "pdf", "application/pdf",
                "docx", "application/vnd.openxmlformats-officedocument.wordprocessingml.document",
                "jpg", "image/jpeg",
                "jpeg", "image/jpeg",
                "png", "image/png").get(extension);
    }

    /** Download payload: the file resource plus the download filename. */
    public record StoredFile(Resource resource, String filename) {
    }
}
