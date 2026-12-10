package com.college.doccategorization.service;

import com.college.doccategorization.dto.DocumentResponse;
import com.college.doccategorization.dto.UploadResponse;
import com.college.doccategorization.entity.Document;
import com.college.doccategorization.exception.DocumentNotFoundException;
import com.college.doccategorization.exception.InvalidFileException;
import com.college.doccategorization.repository.DocumentRepository;
import com.college.doccategorization.util.FileValidationUtil;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.mock.web.MockMultipartFile;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Unit tests for the document service, with storage and repository mocked.
 */
@ExtendWith(MockitoExtension.class)
class DocumentServiceTest {

    @Mock
    private DocumentRepository repository;

    @Mock
    private FileStorageService storageService;

    private final FileValidationUtil validationUtil = new FileValidationUtil();

    private DocumentService service;

    @BeforeEach
    void setUp() {
        service = new DocumentService(repository, storageService, validationUtil);
    }

    private MockMultipartFile validPdf(String name) {
        return new MockMultipartFile("file", name, "application/pdf", "%PDF-1.4 hello".getBytes());
    }

    @Test
    void uploadStoresFileAndSavesMetadata() {
        MockMultipartFile file = validPdf("notes.pdf");
        when(storageService.store(any(), anyString())).thenReturn("uuid.pdf");
        when(repository.save(any(Document.class))).thenAnswer(inv -> {
            Document d = inv.getArgument(0);
            d.setId(1L);
            return d;
        });

        DocumentResponse response = service.upload(file);

        assertNotNull(response.getId());
        assertEquals("notes.pdf", response.getOriginalFilename());
        assertEquals("application/pdf", response.getFileType());
        assertEquals("pdf", response.getFileExtension());
        assertEquals(file.getSize(), response.getFileSize());
        assertEquals("/api/documents/1/download", response.getDownloadUrl());

        ArgumentCaptor<Document> captor = ArgumentCaptor.forClass(Document.class);
        verify(repository).save(captor.capture());
        Document saved = captor.getValue();
        assertEquals("uuid.pdf", saved.getStoredFilename());
        assertEquals("uuid.pdf", saved.getFilePath());
        assertNotNull(saved.getUploadDate());
    }

    @Test
    void uploadRejectsInvalidFileAndNeverStores() {
        MockMultipartFile bad = new MockMultipartFile("file", "bad.exe", "application/octet-stream", "x".getBytes());

        assertThrows(InvalidFileException.class, () -> service.upload(bad));
        verify(storageService, never()).store(any(), anyString());
        verify(repository, never()).save(any());
    }

    @Test
    void uploadMultipleSavesValidAndReportsInvalid() {
        MockMultipartFile valid = validPdf("ok.pdf");
        MockMultipartFile invalid = new MockMultipartFile("file", "bad.txt", "text/plain", "x".getBytes());
        when(storageService.store(any(), anyString())).thenReturn("uuid.pdf");
        when(repository.save(any(Document.class))).thenAnswer(inv -> {
            Document d = inv.getArgument(0);
            d.setId(1L);
            return d;
        });

        UploadResponse response = service.uploadMultiple(new MockMultipartFile[]{valid, invalid});

        assertEquals("PARTIAL", response.getStatus());
        assertEquals(1, response.getDocuments().size());
        assertEquals(1, response.getFailed().size());
        assertEquals("bad.txt", response.getFailed().get(0).getFilename());
    }

    @Test
    void uploadMultipleRejectsEmptySelection() {
        assertThrows(InvalidFileException.class,
                () -> service.uploadMultiple(new MockMultipartFile[0]));
    }

    @Test
    void getByIdThrowsWhenMissing() {
        when(repository.findById(42L)).thenReturn(Optional.empty());
        assertThrows(DocumentNotFoundException.class, () -> service.getById(42L));
    }

    @Test
    void deleteRemovesRecordAndFile() {
        Document document = new Document();
        document.setId(5L);
        document.setStoredFilename("stored.pdf");
        when(repository.findById(5L)).thenReturn(Optional.of(document));

        service.delete(5L);

        verify(storageService).delete("stored.pdf");
        verify(repository).delete(document);
    }

    @Test
    void getAllMapsEntities() {
        Document document = new Document();
        document.setId(1L);
        document.setOriginalFilename("a.pdf");
        document.setFileType("application/pdf");
        document.setFileExtension("pdf");
        document.setFileSize(10L);
        document.setUploadDate(java.time.LocalDateTime.now());
        when(repository.findAll()).thenReturn(List.of(document));

        List<DocumentResponse> all = service.getAll();
        assertEquals(1, all.size());
        assertTrue(all.get(0).getDownloadUrl().endsWith("/download"));
    }
}
