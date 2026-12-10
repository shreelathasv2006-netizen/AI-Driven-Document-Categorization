package com.college.doccategorization.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Filesystem storage locations, configured through application.properties
 * (app.storage.*). Paths may be relative to the working directory or absolute.
 */
@ConfigurationProperties(prefix = "app.storage")
public class StorageProperties {

    private String root;
    private String uploads;
    private String processed;
    private String temporary;

    public String getRoot() {
        return root;
    }

    public void setRoot(String root) {
        this.root = root;
    }

    public String getUploads() {
        return uploads;
    }

    public void setUploads(String uploads) {
        this.uploads = uploads;
    }

    public String getProcessed() {
        return processed;
    }

    public void setProcessed(String processed) {
        this.processed = processed;
    }

    public String getTemporary() {
        return temporary;
    }

    public void setTemporary(String temporary) {
        this.temporary = temporary;
    }
}
