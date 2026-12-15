
package com.college.doccategorization.exception;

import com.college.doccategorization.dto.ApiErrorResponse;
import com.college.doccategorization.dto.ApiResponse;

import jakarta.servlet.http.HttpServletRequest;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.core.userdetails.UsernameNotFoundException;

import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.bind.MethodArgumentTypeMismatchException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.multipart.MaxUploadSizeExceededException;
import org.springframework.web.multipart.MultipartException;

import java.util.List;
import java.util.stream.Collectors;

@RestControllerAdvice
public class GlobalExceptionHandler {

    private static final Logger log =
            LoggerFactory.getLogger(GlobalExceptionHandler.class);

    // ---------------------------------------------------------
    // DOCUMENT MANAGEMENT EXCEPTIONS
    // ---------------------------------------------------------

    @ExceptionHandler(InvalidFileException.class)
    public ResponseEntity<ApiErrorResponse> handleInvalidFile(
            InvalidFileException ex, HttpServletRequest request) {

        return error(HttpStatus.BAD_REQUEST, "Invalid File",
                ex.getMessage(), request);
    }

    @ExceptionHandler(DocumentNotFoundException.class)
    public ResponseEntity<ApiErrorResponse> handleDocumentNotFound(
            DocumentNotFoundException ex, HttpServletRequest request) {

        log.warn("Document not found: {}", ex.getMessage());

        return error(HttpStatus.NOT_FOUND, "Not Found",
                ex.getMessage(), request);
    }

    @ExceptionHandler(MaxUploadSizeExceededException.class)
    public ResponseEntity<ApiErrorResponse> handleMaxSize(
            MaxUploadSizeExceededException ex, HttpServletRequest request) {

        log.debug("Upload size exceeded: {}", ex.getMessage());

        return error(HttpStatus.PAYLOAD_TOO_LARGE, "Payload Too Large",
                "File exceeds the maximum permitted upload size.", request);
    }

    @ExceptionHandler(MultipartException.class)
    public ResponseEntity<ApiErrorResponse> handleMultipart(
            MultipartException ex, HttpServletRequest request) {

        log.debug("Multipart error: {}", ex.getMessage());

        return error(HttpStatus.BAD_REQUEST, "Bad Request",
                "Malformed multipart request. Please retry the upload.", request);
    }

    @ExceptionHandler(FileStorageException.class)
    public ResponseEntity<ApiErrorResponse> handleFileStorage(
            FileStorageException ex, HttpServletRequest request) {

        log.error("File storage failure", ex);

        return error(HttpStatus.INTERNAL_SERVER_ERROR, "Storage Error",
                "The document could not be stored.", request);
    }

    @ExceptionHandler(StorageException.class)
    public ResponseEntity<ApiErrorResponse> handleStorage(
            StorageException ex, HttpServletRequest request) {

        log.error("Storage error: {}", ex.getMessage(), ex);

        HttpStatus status = ex.getMessage() != null
                && ex.getMessage().contains("Path traversal")
                ? HttpStatus.BAD_REQUEST
                : HttpStatus.INTERNAL_SERVER_ERROR;

        return error(status, "Storage Error", ex.getMessage(), request);
    }

    @ExceptionHandler(ExtractionException.class)
    public ResponseEntity<ApiErrorResponse> handleExtraction(
            ExtractionException ex, HttpServletRequest request) {

        log.error("Extraction error: {}", ex.getMessage(), ex);

        return error(HttpStatus.INTERNAL_SERVER_ERROR, "Extraction Failed",
                ex.getMessage(), request);
    }

    // ---------------------------------------------------------
    // AUTHENTICATION EXCEPTIONS
    // ---------------------------------------------------------

    @ExceptionHandler(BadRequestException.class)
    public ResponseEntity<ApiResponse<Void>> handleBadRequest(
            BadRequestException ex) {

        return ResponseEntity.badRequest()
                .body(ApiResponse.error(ex.getMessage()));
    }

    @ExceptionHandler(ResourceNotFoundException.class)
    public ResponseEntity<ApiResponse<Void>> handleResourceNotFound(
            ResourceNotFoundException ex) {

        return ResponseEntity.status(HttpStatus.NOT_FOUND)
                .body(ApiResponse.error(ex.getMessage()));
    }

    @ExceptionHandler({
            BadCredentialsException.class,
            UsernameNotFoundException.class
    })
    public ResponseEntity<ApiResponse<Void>> handleBadCredentials(
            RuntimeException ex) {

        return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                .body(ApiResponse.error(
                        "Invalid email/username or password"));
    }

    // ---------------------------------------------------------
    // VALIDATION EXCEPTIONS
    // ---------------------------------------------------------

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<ApiErrorResponse> handleValidation(
            MethodArgumentNotValidException ex,
            HttpServletRequest request) {

        List<String> fieldErrors = ex.getBindingResult()
                .getFieldErrors()
                .stream()
                .map(fieldError ->
                        fieldError.getField() + ": "
                                + fieldError.getDefaultMessage())
                .collect(Collectors.toList());

        ApiErrorResponse body = ApiErrorResponse.of(
                400,
                "Validation Failed",
                "One or more fields failed validation",
                request.getRequestURI()
        );

        body.setFieldErrors(fieldErrors);

        return ResponseEntity.badRequest().body(body);
    }

    @ExceptionHandler(MissingServletRequestParameterException.class)
    public ResponseEntity<ApiErrorResponse> handleMissingParameter(
            MissingServletRequestParameterException ex,
            HttpServletRequest request) {

        return error(HttpStatus.BAD_REQUEST, "Bad Request",
                ex.getMessage(), request);
    }

    @ExceptionHandler(MethodArgumentTypeMismatchException.class)
    public ResponseEntity<ApiErrorResponse> handleTypeMismatch(
            MethodArgumentTypeMismatchException ex,
            HttpServletRequest request) {

        String message = "Invalid value '" + ex.getValue()
                + "' for parameter '" + ex.getName() + "'";

        return error(HttpStatus.BAD_REQUEST, "Bad Request",
                message, request);
    }

    // ---------------------------------------------------------
    // COMMON ERROR RESPONSE
    // ---------------------------------------------------------

    @ExceptionHandler(Exception.class)
    public ResponseEntity<ApiErrorResponse> handleGeneric(
            Exception ex, HttpServletRequest request) {

        log.error("Unhandled server error at {}",
                request.getRequestURI(), ex);

        return error(
                HttpStatus.INTERNAL_SERVER_ERROR,
                "Internal Server Error",
                "An unexpected error occurred. Please try again.",
                request
        );
    }

    private ResponseEntity<ApiErrorResponse> error(
            HttpStatus status,
            String title,
            String message,
            HttpServletRequest request) {

        return ResponseEntity.status(status).body(
                ApiErrorResponse.of(
                        status.value(),
                        title,
                        message,
                        request.getRequestURI()
                )
        );
    }
}
