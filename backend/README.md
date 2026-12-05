# Backend – Spring Boot

> **Status:** Initial scaffold. No business logic implemented.

## Overview

The Spring Boot backend serves as the main application server. It exposes REST APIs consumed by the frontend and communicates with the Python AI service for document classification and OCR.

## Technology

- Java 25 (LTS)
- Spring Boot 3.x
- Spring Security + OAuth2
- Spring Data JPA (MySQL)
- Apache PDFBox, Apache POI
- Maven

## Package Structure

```
com.college.doccategorization
├── config/           # SecurityConfig, CorsConfig, AppConfig
├── controller/       # REST controllers (@RestController)
├── service/          # Business logic interfaces and implementations
├── repository/       # Spring Data JPA repositories
├── entity/           # JPA entities mapped to database tables
├── dto/              # Request and response data transfer objects
├── security/         # JWT filters, OAuth2 handlers, UserDetailsService
├── exception/        # Custom exceptions and @ControllerAdvice handlers
└── util/             # File handling, text extraction, helper classes
```

## Running Locally

```bash
# From the backend/ directory
./mvnw spring-boot:run          # Linux / macOS
mvnw.cmd spring-boot:run        # Windows
```

Requires a running MySQL instance and `.env` values set. See the root README for full setup instructions.

## Running Tests

```bash
./mvnw test
```
