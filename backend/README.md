
# AI-Driven Document Categorization System

## Backend – Spring Boot

This project contains the backend implementation of the AI-Driven Document Categorization system.

The backend integrates user authentication, document upload, document storage, document retrieval, and AI-assisted document processing.

---

# Member 1 – User Authentication & Dashboard Module

## Overview

This module implements user authentication and dashboard functionality.

**Technologies:** Java, Spring Boot 3.3.4, Spring Security, Spring Data JPA, Spring OAuth2 Client, MySQL 8, BCrypt.

### Features

- User registration
- User login using email or username
- Password encryption using BCrypt
- Session-based authentication
- Google OAuth2 login
- User dashboard
- Session verification
- User logout

## Project Requirements

| Tool | Version |
|---|---|
| JDK | 21 |
| Maven | 3.9.x |
| MySQL | 8.0+ |
| Browser | Any modern browser |

## MySQL Database Setup

Create the database:

```sql
CREATE DATABASE IF NOT EXISTS ai_document_categorization
    CHARACTER SET utf8mb4
    COLLATE utf8mb4_unicode_ci;
```

The users table is created automatically by Hibernate when configured with `ddl-auto=update`.

## Environment Variables

| Variable | Description |
|---|---|
| DB_HOST | MySQL hostname |
| DB_PORT | MySQL port |
| DB_NAME | Database name |
| DB_USERNAME | MySQL username |
| DB_PASSWORD | MySQL password |
| GOOGLE_CLIENT_ID | Google OAuth Client ID |
| GOOGLE_CLIENT_SECRET | Google OAuth Client Secret |
| SERVER_PORT | Backend server port |

## Google OAuth2 Setup

1. Open Google Cloud Console.
2. Create or select a project.
3. Navigate to APIs & Services → Credentials.
4. Create an OAuth 2.0 Client ID.
5. Select Web Application.
6. Add the redirect URI:

```text
http://localhost:8080/login/oauth2/code/google
```

7. Configure the Client ID and Client Secret in the local application properties.

## Authentication API Endpoints

Base URL: `http://localhost:8080/api/auth`

| Method | Endpoint | Description |
|---|---|---|
| POST | /register | Register a user |
| POST | /login | Authenticate a user |
| GET | /me | Get current user profile |
| POST | /logout | Logout and invalidate session |

### Login Request

```json
{
  "identifier": "john@example.com",
  "password": "Secret123"
}
```

The identifier accepts either an email address or username.

### Registration Request

```json
{
  "fullName": "John Doe",
  "username": "johndoe",
  "email": "john@example.com",
  "password": "Secret123",
  "confirmPassword": "Secret123"
}
```

## Security

- Passwords are stored using BCrypt hashing.
- Session-based authentication uses JSESSIONID.
- Protected endpoints require authentication.
- Unauthenticated API requests return HTTP 401.
- Google OAuth2 accounts are supported.
- Dashboard session verification uses `/api/auth/me`.

---

# Member 2 – Document Upload & Storage Module

## Overview

Document upload and storage functionality is implemented in the backend.

### Features

- Document upload
- Document metadata storage
- Centralized file storage
- Document retrieval
- Document download
- H2 development database support
- MySQL production database support

See the detailed setup guide:

`docs/setup/member2-document-upload-storage.md`

## Development Configuration – H2

The development profile uses a local H2 file database.

From the project root, run:

```powershell
.\run-dev.cmd
```

Alternatively, run the backend manually:

```powershell
& "$env:TEMP\maven\apache-maven-3.9.6\bin\mvn.cmd" -f backend\pom.xml -DskipTests package

java -jar backend\target\doc-categorization-0.0.1-SNAPSHOT.jar --spring.profiles.active=dev
```

The development configuration:

- Uses an H2 file database.
- Persists metadata across restarts.
- Stores uploaded documents in `storage/uploads`.
- Does not require MySQL credentials.

H2 console:

`http://localhost:8080/h2-console`

JDBC URL:

```text
jdbc:h2:file:./data/doc-categorization;MODE=MySQL
```

## Production Configuration – MySQL

Configure the environment variables:

```powershell
$env:JAVA_HOME = 'C:\Program Files\Java\jdk-17'
$env:DB_PASSWORD = 'your_mysql_password'
$env:DB_USERNAME = 'root'
```

Start the backend:

```powershell
& "$env:TEMP\maven\apache-maven-3.9.6\bin\mvn.cmd" -f backend\pom.xml spring-boot:run
```

The API is available at:

`http://localhost:8080`

## Frontend Access

Open the document management page:

`frontend/pages/documents.html`

---

# Project Structure

```text
backend/
├── src/main/java/com/college/doccategorization/
│   ├── config/
│   ├── controller/
│   ├── dto/
│   ├── entity/
│   ├── exception/
│   ├── repository/
│   ├── security/
│   └── service/
│
├── src/main/resources/
│   ├── application.properties
│   └── application-dev.properties
│
└── pom.xml

frontend/
├── login.html
├── register.html
├── dashboard.html
├── pages/
│   └── documents.html
└── assets/
    ├── css/
    └── js/

database/
└── schema/
```

---

# Important Notes

- Both authentication and document management modules are maintained in the same backend application.
- Existing document upload and storage functionality must be preserved.
- Authentication and document management must work together.
- Uploaded documents must remain accessible through the existing retrieval and download functionality.
- Development and production database configurations must remain separate.
