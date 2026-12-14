package com.college.doccategorization.config;

import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.ResourceHandlerRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

import java.nio.file.Path;
import java.nio.file.Paths;

/**
 * Configures Spring Boot to serve the static frontend from the /frontend
 * sibling directory when running with {@code mvnw spring-boot:run} from
 * inside the /backend folder.
 *
 * <p>Mapping: http://localhost:8080/login.html  → frontend/login.html
 *
 * <p>The frontend path is resolved relative to the current working directory
 * (the backend module root) so it works from any terminal location as long as
 * the standard project layout is maintained.
 */
@Configuration
public class WebMvcConfig implements WebMvcConfigurer {

    @Override
    public void addResourceHandlers(ResourceHandlerRegistry registry) {
        // Resolve frontend directory relative to the backend working directory
        Path frontendPath = Paths.get("").toAbsolutePath()
                .getParent()      // go up from backend/ to project root
                .resolve("frontend");

        String frontendUri = frontendPath.toUri().toString();
        if (!frontendUri.endsWith("/")) {
            frontendUri = frontendUri + "/";
        }

        // Serve all frontend static files at the root path
        registry.addResourceHandler("/**")
                .addResourceLocations(frontendUri);
    }
}
