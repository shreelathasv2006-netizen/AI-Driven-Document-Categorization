package com.college.doccategorization.util;

import com.college.doccategorization.exception.InvalidFileException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockMultipartFile;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

/**
 * Unit tests for uploaded-file validation: extensions, MIME types, magic
 * bytes, empty files, oversized files and unsafe filenames.
 */
class FileValidationUtilTest {

    private FileValidationUtil util;

    @BeforeEach
    void setUp() {
        util = new FileValidationUtil();
    }

    private byte[] pdfBytes(String content) {
        return ("%PDF-1.4\n" + content).getBytes();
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

    @Test
    void acceptsValidPdf() {
        MockMultipartFile file = new MockMultipartFile(
                "file", "notes.pdf", "application/pdf", pdfBytes("test content"));
        assertEquals("pdf", assertDoesNotThrow(() -> util.validate(file)));
    }

    @Test
    void acceptsValidDocx() throws Exception {
        MockMultipartFile file = new MockMultipartFile(
                "file", "report.docx",
                "application/vnd.openxmlformats-officedocument.wordprocessingml.document",
                docxBytes());
        assertEquals("docx", assertDoesNotThrow(() -> util.validate(file)));
    }

    @Test
    void acceptsValidJpg() {
        byte[] jpeg = new byte[16];
        jpeg[0] = (byte) 0xFF;
        jpeg[1] = (byte) 0xD8;
        jpeg[2] = (byte) 0xFF;
        jpeg[3] = (byte) 0xE0;
        MockMultipartFile file = new MockMultipartFile("file", "photo.jpg", "image/jpeg", jpeg);
        assertEquals("jpg", assertDoesNotThrow(() -> util.validate(file)));
    }

    @Test
    void acceptsValidPng() {
        byte[] png = new byte[16];
        png[0] = (byte) 0x89;
        png[1] = 'P';
        png[2] = 'N';
        png[3] = 'G';
        png[4] = 0x0D;
        png[5] = 0x0A;
        png[6] = 0x1A;
        png[7] = 0x0A;
        MockMultipartFile file = new MockMultipartFile("file", "diagram.png", "image/png", png);
        assertEquals("png", assertDoesNotThrow(() -> util.validate(file)));
    }

    @Test
    void rejectsUnsupportedExtension() {
        MockMultipartFile file = new MockMultipartFile(
                "file", "virus.exe", "application/octet-stream", pdfBytes("x"));
        assertThrows(InvalidFileException.class, () -> util.validate(file));
    }

    @Test
    void rejectsEmptyFile() {
        MockMultipartFile file = new MockMultipartFile("file", "empty.pdf", "application/pdf", new byte[0]);
        InvalidFileException ex = assertThrows(InvalidFileException.class, () -> util.validate(file));
        assertEquals("The uploaded file is empty or missing.", ex.getMessage());
    }

    @Test
    void rejectsFileLargerThan10Mb() {
        MockMultipartFile file = new MockMultipartFile(
                "file", "big.pdf", "application/pdf", new byte[0]) {
            @Override
            public long getSize() {
                return 10L * 1024 * 1024 + 1;
            }

            @Override
            public boolean isEmpty() {
                return false;
            }

            @Override
            public InputStream getInputStream() {
                return new ByteArrayInputStream(pdfBytes("x"));
            }
        };
        InvalidFileException ex = assertThrows(InvalidFileException.class, () -> util.validate(file));
        assertEquals("File 'big.pdf' is larger than the maximum permitted size of 10 MB.", ex.getMessage());
    }

    @Test
    void rejectsMismatchedMimeAndExtension() {
        MockMultipartFile file = new MockMultipartFile(
                "file", "fake.pdf", "image/png", pdfBytes("x"));
        assertThrows(InvalidFileException.class, () -> util.validate(file));
    }

    @Test
    void rejectsFileWithWrongMagicBytes() {
        MockMultipartFile file = new MockMultipartFile(
                "file", "not-a-pdf.pdf", "application/pdf", "plain text, not a pdf".getBytes());
        InvalidFileException ex = assertThrows(InvalidFileException.class, () -> util.validate(file));
        assertEquals("The file is not a valid PDF document.", ex.getMessage());
    }

    @Test
    void rejectsZipThatIsNotDocx() throws Exception {
        byte[] zipBytes;
        try (ByteArrayOutputStream bos = new ByteArrayOutputStream();
             ZipOutputStream zip = new ZipOutputStream(bos)) {
            zip.putNextEntry(new ZipEntry("random.txt"));
            zip.write("hello".getBytes());
            zip.closeEntry();
            zip.finish();
            zipBytes = bos.toByteArray();
        }
        MockMultipartFile file = new MockMultipartFile(
                "file", "archive.docx",
                "application/vnd.openxmlformats-officedocument.wordprocessingml.document",
                zipBytes);
        assertThrows(InvalidFileException.class, () -> util.validate(file));
    }

    @Test
    void sanitisesPathTraversalInFilename() {
        assertEquals("report.pdf", util.sanitiseFilename("../../etc/report.pdf"));
        assertEquals("report.pdf", util.sanitiseFilename("..\\..\\report.pdf"));
        assertEquals("b.pdf", util.sanitiseFilename("a/b.pdf"));
        assertEquals("b.pdf", util.sanitiseFilename("a\\b.pdf"));
    }

    @Test
    void rejectsMissingFilename() {
        assertThrows(InvalidFileException.class, () -> util.sanitiseFilename("  "));
        assertThrows(InvalidFileException.class, () -> util.sanitiseFilename(null));
    }
}
