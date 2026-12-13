package com.college.doccategorization.config;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

/**
 * Binds the app.storage.* properties from application.properties.
 *
 * Supports configurable filesystem storage locations with default values.
 */
@Component
@ConfigurationProperties(prefix = "app.storage")
public class StorageProperties {

    private String root = "./storage";
    private String uploads = "./storage/uploads";
    private String processed = "./storage/processed";
    private String temporary = "./storage/temporary";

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