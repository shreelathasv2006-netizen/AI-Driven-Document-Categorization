package com.college.doccategorization;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;

/**
 * Entry point of the AI-Driven Document Categorization backend.
 */
@SpringBootApplication
@ConfigurationPropertiesScan
public class DocCategorizationApplication {

    public static void main(String[] args) {
        SpringApplication.run(DocCategorizationApplication.class, args);
    }
}
