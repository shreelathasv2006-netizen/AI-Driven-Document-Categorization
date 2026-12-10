package com.college.doccategorization.controller;

import com.college.doccategorization.repository.DocumentRepository;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.MockMvc;

import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;
import java.io.ByteArrayOutputStream;

import static org.hamcrest.Matchers.endsWith;
import static org.hamcrest.Matchers.greaterThan;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.is;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Integration tests for the document upload REST API.
 * Uses H2 in-memory database (configured in test resources) and a real
 * storage service writing to target/test-storage.
 */
@SpringBootTest
@AutoConfigureMockMvc
class DocumentControllerIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private DocumentRepository documentRepository;

    @AfterEach
    void tearDown() {
        documentRepository.deleteAll();
    }

    private byte[] pdfBytes() {
        return "%PDF-1.4 integration test".getBytes();
    }

    private byte[] docxBytes() throws Exception {
        try (ByteArrayOutputStream bos = new ByteArrayOutputStream();
             ZipOutputStream zip = new ZipOutputStream(bos)) {
            zip.putNextEntry(new ZipEntry("[Content_Types].xml"));
            zip.write("<Types/>".getBytes());
            zip.closeEntry();
            zip.putNextEntry(new ZipEntry("word/document.xml"));
            zip.write("<w:document/>".getBytes());
            zip.closeEntry();
            zip.finish();
            return bos.toByteArray();
        }
    }

    private byte[] jpegBytes() {
        byte[] jpeg = new byte[16];
        jpeg[0] = (byte) 0xFF;
        jpeg[1] = (byte) 0xD8;
        jpeg[2] = (byte) 0xFF;
        jpeg[3] = (byte) 0xE0;
        return jpeg;
    }

    private byte[] pngBytes() {
        byte[] png = new byte[16];
        png[0] = (byte) 0x89;
        png[1] = 'P';
        png[2] = 'N';
        png[3] = 'G';
        png[4] = 0x0D;
        png[5] = 0x0A;
        png[6] = 0x1A;
        png[7] = 0x0A;
        return png;
    }

    // -------------------------------------------------------------------------
    // Single-file upload
    // -------------------------------------------------------------------------

    @Test
    void uploadValidPdf() throws Exception {
        MockMultipartFile file = new MockMultipartFile("file", "sample.pdf", "application/pdf", pdfBytes());
        mockMvc.perform(multipart("/api/documents/upload").file(file))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status", is("SUCCESS")))
                .andExpect(jsonPath("$.document.id").value(greaterThan(0)))
                .andExpect(jsonPath("$.document.originalFilename", is("sample.pdf")))
                .andExpect(jsonPath("$.document.fileExtension", is("pdf")))
                .andExpect(jsonPath("$.document.downloadUrl", endsWith("/download")));
    }

    @Test
    void uploadValidDocx() throws Exception {
        MockMultipartFile file = new MockMultipartFile("file", "report.docx",
                "application/vnd.openxmlformats-officedocument.wordprocessingml.document", docxBytes());
        mockMvc.perform(multipart("/api/documents/upload").file(file))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status", is("SUCCESS")));
    }

    @Test
    void uploadValidJpg() throws Exception {
        MockMultipartFile file = new MockMultipartFile("file", "photo.jpg", "image/jpeg", jpegBytes());
        mockMvc.perform(multipart("/api/documents/upload").file(file))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status", is("SUCCESS")));
    }

    @Test
    void uploadValidPng() throws Exception {
        MockMultipartFile file = new MockMultipartFile("file", "diagram.png", "image/png", pngBytes());
        mockMvc.perform(multipart("/api/documents/upload").file(file))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status", is("SUCCESS")));
    }

    @Test
    void uploadUnsupportedFileReturns400() throws Exception {
        MockMultipartFile file = new MockMultipartFile("file", "malware.exe",
                "application/octet-stream", "binary".getBytes());
        mockMvc.perform(multipart("/api/documents/upload").file(file))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status", is(400)));
    }

    @Test
    void uploadEmptyFileReturns400() throws Exception {
        MockMultipartFile file = new MockMultipartFile("file", "empty.pdf", "application/pdf", new byte[0]);
        mockMvc.perform(multipart("/api/documents/upload").file(file))
                .andExpect(status().isBadRequest());
    }

    // -------------------------------------------------------------------------
    // Multiple-file upload
    // -------------------------------------------------------------------------

    @Test
    void uploadMultipleFiles() throws Exception {
        MockMultipartFile pdf = new MockMultipartFile("files", "a.pdf", "application/pdf", pdfBytes());
        MockMultipartFile png = new MockMultipartFile("files", "b.png", "image/png", pngBytes());
        mockMvc.perform(multipart("/api/documents/upload-multiple").file(pdf).file(png))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status", is("SUCCESS")))
                .andExpect(jsonPath("$.documents", hasSize(2)))
                .andExpect(jsonPath("$.failed", hasSize(0)));
    }

    @Test
    void uploadMultipleWithOneInvalidReturnsPartial() throws Exception {
        MockMultipartFile pdf = new MockMultipartFile("files", "a.pdf", "application/pdf", pdfBytes());
        MockMultipartFile bad = new MockMultipartFile("files", "b.txt", "text/plain", "text".getBytes());
        mockMvc.perform(multipart("/api/documents/upload-multiple").file(pdf).file(bad))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status", is("PARTIAL")))
                .andExpect(jsonPath("$.documents", hasSize(1)))
                .andExpect(jsonPath("$.failed", hasSize(1)));
    }

    // -------------------------------------------------------------------------
    // List, retrieve, download, delete
    // -------------------------------------------------------------------------

    @Test
    void getAllReturnsDocumentList() throws Exception {
        MockMultipartFile file = new MockMultipartFile("file", "sample.pdf", "application/pdf", pdfBytes());
        mockMvc.perform(multipart("/api/documents/upload").file(file)).andExpect(status().isOk());

        mockMvc.perform(get("/api/documents"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(greaterThan(0))));
    }

    @Test
    void getByIdReturnsDocument() throws Exception {
        MockMultipartFile file = new MockMultipartFile("file", "sample.pdf", "application/pdf", pdfBytes());
        String responseBody = mockMvc.perform(multipart("/api/documents/upload").file(file))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();

        // Extract id from response JSON manually
        int idStart = responseBody.indexOf("\"id\":") + 5;
        int idEnd = responseBody.indexOf(",", idStart);
        Long id = Long.parseLong(responseBody.substring(idStart, idEnd).trim());

        mockMvc.perform(get("/api/documents/" + id))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id", is(id.intValue())));
    }

    @Test
    void getByIdMissingReturns404() throws Exception {
        mockMvc.perform(get("/api/documents/999999"))
                .andExpect(status().isNotFound());
    }

    @Test
    void downloadReturnsFileContent() throws Exception {
        MockMultipartFile file = new MockMultipartFile("file", "sample.pdf", "application/pdf", pdfBytes());
        String responseBody = mockMvc.perform(multipart("/api/documents/upload").file(file))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();

        int idStart = responseBody.indexOf("\"id\":") + 5;
        int idEnd = responseBody.indexOf(",", idStart);
        Long id = Long.parseLong(responseBody.substring(idStart, idEnd).trim());

        mockMvc.perform(get("/api/documents/" + id + "/download"))
                .andExpect(status().isOk())
                .andExpect(content().bytes(pdfBytes()));
    }

    @Test
    void deleteRemovesDocument() throws Exception {
        MockMultipartFile file = new MockMultipartFile("file", "sample.pdf", "application/pdf", pdfBytes());
        String responseBody = mockMvc.perform(multipart("/api/documents/upload").file(file))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();

        int idStart = responseBody.indexOf("\"id\":") + 5;
        int idEnd = responseBody.indexOf(",", idStart);
        Long id = Long.parseLong(responseBody.substring(idStart, idEnd).trim());

        mockMvc.perform(delete("/api/documents/" + id))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status", is("SUCCESS")));

        mockMvc.perform(get("/api/documents/" + id))
                .andExpect(status().isNotFound());
    }
}
