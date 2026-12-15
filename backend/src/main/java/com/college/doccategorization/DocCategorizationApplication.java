
package com.college.doccategorization;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;

/**
 * Application entry point for the AI-Driven Document Categorization
 * and Retrieval System.
 */
@SpringBootApplication
@ConfigurationPropertiesScan
public class DocCategorizationApplication {

    public static void main(String[] args) {
        SpringApplication.run(DocCategorizationApplication.class, args);
    }
}
