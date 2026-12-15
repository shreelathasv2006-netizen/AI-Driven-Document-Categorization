package com.college.doccategorization.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Location of the Python AI service, configured through the
 * "ai.service.base-url" property (environment variable AI_SERVICE_URL).
 */
@ConfigurationProperties(prefix = "ai.service")
public class AiServiceProperties {

    /** Base URL of the FastAPI AI service. */
    private String baseUrl = "http://localhost:8000";

    public String getBaseUrl() {
        return baseUrl;
    }

    public void setBaseUrl(String baseUrl) {
        this.baseUrl = baseUrl;
    }
}
