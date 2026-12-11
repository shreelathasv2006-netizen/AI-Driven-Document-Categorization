package com.college.doccategorization.config;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

/**
 * Binds the {@code app.storage.*} properties from {@code application.properties}.
 *
 * <p>All storage paths are relative to the storage root so the root directory
 * can be relocated without a data migration.</p>
 */
@Component
@ConfigurationProperties(prefix = "app.storage")
public class StorageProperties {

    /** Absolute or relative path to the storage root directory. */
    private String root = "./storage";

    /** Sub-directory for raw uploaded files. */
    private String uploads = "./storage/uploads";

    /** Sub-directory for processed/extracted output. */
    private String processed = "./storage/processed";

    /** Sub-directory for temporary OCR working files. */
    private String temporary = "./storage/temporary";

    // -------------------------------------------------------------------------
    // Getters and setters
    // -------------------------------------------------------------------------

    public String getRoot() { return root; }
    public void setRoot(String root) { this.root = root; }

    public String getUploads() { return uploads; }
    public void setUploads(String uploads) { this.uploads = uploads; }

    public String getProcessed() { return processed; }
    public void setProcessed(String processed) { this.processed = processed; }

    public String getTemporary() { return temporary; }
    public void setTemporary(String temporary) { this.temporary = temporary; }
}
