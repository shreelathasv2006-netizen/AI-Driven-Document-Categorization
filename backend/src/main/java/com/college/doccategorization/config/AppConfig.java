package com.college.doccategorization.config;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.client.RestTemplate;

/**
 * General application configuration.
 *
 * <p>Provides the {@link RestTemplate} bean used by services that communicate
 * with the Python FastAPI AI service over HTTP.</p>
 */
@Configuration
@EnableConfigurationProperties(StorageProperties.class)
public class AppConfig {

    /**
     * Base URL of the Python FastAPI AI service.
     * Defaults to {@code http://localhost:8000} when the environment variable
     * {@code AI_SERVICE_URL} is not set.
     */
    @Value("${ai.service.base-url:http://localhost:8000}")
    private String aiServiceBaseUrl;

    /**
     * {@link RestTemplate} for synchronous HTTP calls to the FastAPI AI service.
     *
     * <p>For production use, consider configuring timeouts and a connection pool.
     * The base URL is intentionally not set here so each service can construct
     * the full URL with path parameters.</p>
     */
    @Bean
    public RestTemplate restTemplate() {
        return new RestTemplate();
    }

    public String getAiServiceBaseUrl() {
        return aiServiceBaseUrl;
    }
}
