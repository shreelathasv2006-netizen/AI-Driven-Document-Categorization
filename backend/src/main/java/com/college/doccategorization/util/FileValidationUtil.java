package com.college.doccategorization.util;

import com.college.doccategorization.exception.InvalidFileException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.lang.Nullable;
import org.springframework.stereotype.Component;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.io.InputStream;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;

/**
 * Server-side validation of uploaded documents.
 *
 * A file is accepted only when the extension, the declared MIME type and the
 * actual file signature (magic bytes) all agree with a supported format:
 * PDF, DOCX, JPEG or PNG. Empty files, oversized files and unsafe filenames
 * are rejected.
 */
@Component
public class FileValidationUtil {

    private static final Logger log = LoggerFactory.getLogger(FileValidationUtil.class);

    /** Maximum size of a single uploaded file: 10 MB. */
    public static final long MAX_FILE_SIZE_BYTES = 10L * 1024 * 1024;

    /** Allowed extensions, lowercase, without the leading dot. */
    private static final Set<String> ALLOWED_EXTENSIONS = Set.of("pdf", "docx", "jpg", "jpeg", "png");

    /** Expected MIME types per extension. */
    private static final Map<String, String> EXTENSION_TO_MIME = Map.of(
            "pdf", "application/pdf",
            "docx", "application/vnd.openxmlformats-officedocument.wordprocessingml.document",
            "jpg", "image/jpeg",
            "jpeg", "image/jpeg",
            "png", "image/png");

    /** Characters that must never appear in a stored original filename. */
    private static final String UNSAFE_FILENAME_CHARS = "/\\:*?\"<>|\0";

    /**
     * Validates the file and returns its normalised extension.
     *
     * @throws InvalidFileException with a user-friendly message when the
     *         file is rejected
     */
    public String validate(MultipartFile file) {
        if (file == null || file.isEmpty()) {
            throw new InvalidFileException("The uploaded file is empty or missing.");
        }

        if (file.getSize() > MAX_FILE_SIZE_BYTES) {
            throw new InvalidFileException(String.format(
                    "File '%s' is larger than the maximum permitted size of 10 MB.", safeName(file)));
        }

        String extension = extractExtension(file.getOriginalFilename());
        if (!ALLOWED_EXTENSIONS.contains(extension)) {
            throw new InvalidFileException(String.format(
                    "File '%s' has an unsupported format. Allowed formats are PDF, DOCX, JPG, JPEG and PNG.",
                    safeName(file)));
        }

        String declaredMime = file.getContentType();
        if (declaredMime != null && !isAcceptedMime(declaredMime, extension)) {
            throw new InvalidFileException(String.format(
                    "File '%s' declares a content type (%s) that does not match its extension.",
                    safeName(file), declaredMime));
        }

        verifySignature(file, extension);
        return extension;
    }

    /**
     * Strips any directory components and unsafe characters from a
     * client-supplied filename, defending against path traversal.
     * Accepts a null filename, which is rejected.
     */
    public String sanitiseFilename(@Nullable String originalFilename) {
        if (originalFilename == null || originalFilename.isBlank()) {
            throw new InvalidFileException("The file has no filename.");
        }
        String name = originalFilename.replace("\\", "/");
        name = name.substring(name.lastIndexOf('/') + 1).trim();
        if (name.isEmpty() || ".".equals(name) || "..".equals(name)) {
            throw new InvalidFileException("The file has an invalid filename.");
        }
        StringBuilder cleaned = new StringBuilder(name.length());
        for (char c : name.toCharArray()) {
            cleaned.append(UNSAFE_FILENAME_CHARS.indexOf(c) >= 0 ? '_' : c);
        }
        return cleaned.toString();
    }

    /**
     * Verifies the magic bytes at the start of the file's content.
     */
    private void verifySignature(MultipartFile file, String extension) {
        byte[] header = new byte[64];
        int read;
        try (InputStream in = file.getInputStream()) {
            read = in.readNBytes(header, 0, 64);
        } catch (IOException e) {
            log.debug("Could not read the uploaded file to verify its signature", e);
            throw new InvalidFileException("The uploaded file could not be read.");
        }
        if (read == 0) {
            throw new InvalidFileException("The uploaded file is empty.");
        }

        switch (extension) {
            case "pdf" -> {
                if (!startsWith(header, new byte[]{'%', 'P', 'D', 'F'})) {
                    throw new InvalidFileException("The file is not a valid PDF document.");
                }
            }
            case "png" -> {
                if (!startsWith(header, new byte[]{(byte) 0x89, 'P', 'N', 'G', 0x0D, 0x0A, 0x1A, 0x0A})) {
                    throw new InvalidFileException("The file is not a valid PNG image.");
                }
            }
            case "jpg", "jpeg" -> {
                if ((header[0] & 0xFF) != 0xFF || (header[1] & 0xFF) != 0xD8 || (header[2] & 0xFF) != 0xFF) {
                    throw new InvalidFileException("The file is not a valid JPEG image.");
                }
            }
            case "docx" -> {
                // DOCX is a ZIP archive: PK\x03\x04 plus an OOXML content part.
                if (!startsWith(header, new byte[]{'P', 'K', 0x03, 0x04})) {
                    throw new InvalidFileException("The file is not a valid DOCX document.");
                }
                if (!looksLikeDocx(file)) {
                    throw new InvalidFileException("The file is a ZIP archive but not a valid DOCX document.");
                }
            }
            default -> throw new InvalidFileException("Unsupported file format.");
        }
    }

    /**
     * Opens the file as a ZIP archive and checks that it contains the
     * OOXML marker entries of a Word document.
     */
    private boolean looksLikeDocx(MultipartFile file) {
        try (ZipInputStream zip = new ZipInputStream(file.getInputStream())) {
            ZipEntry entry;
            int checked = 0;
            while ((entry = zip.getNextEntry()) != null && checked < 50) {
                String name = entry.getName();
                if (name == null) {
                    continue;
                }
                if (name.equals("[Content_Types].xml") || name.startsWith("word/")) {
                    return true;
                }
                checked++;
            }
            return false;
        } catch (IOException e) {
            log.debug("Could not open the upload as a ZIP archive for the DOCX check", e);
            return false;
        }
    }

    private boolean isAcceptedMime(String declared, String extension) {
        String expected = EXTENSION_TO_MIME.get(extension);
        if (expected == null) {
            return false;
        }
        String normalised = declared.toLowerCase(Locale.ROOT).split(";")[0].trim();
        return expected.equals(normalised)
                || "application/octet-stream".equals(normalised)
                || ("application/zip".equals(normalised) && "docx".equals(extension));
    }

    private String extractExtension(@Nullable String originalFilename) {
        String clean = sanitiseFilename(originalFilename);
        int dot = clean.lastIndexOf('.');
        if (dot < 0 || dot == clean.length() - 1) {
            return "";
        }
        return clean.substring(dot + 1).toLowerCase(Locale.ROOT);
    }

    private boolean startsWith(byte[] data, byte[] prefix) {
        for (int i = 0; i < prefix.length; i++) {
            if (i >= data.length || data[i] != prefix[i]) {
                return false;
            }
        }
        return true;
    }

    private String safeName(MultipartFile file) {
        String name = file.getOriginalFilename();
        return name == null ? "(unnamed)" : name.substring(name.replace('\\', '/').lastIndexOf('/') + 1);
    }
}
