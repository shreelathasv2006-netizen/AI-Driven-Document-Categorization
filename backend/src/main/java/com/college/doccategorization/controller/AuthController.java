package com.college.doccategorization.controller;

import com.college.doccategorization.dto.ApiResponse;
import com.college.doccategorization.dto.LoginRequest;
import com.college.doccategorization.dto.RegisterRequest;
import com.college.doccategorization.dto.UserResponse;
import com.college.doccategorization.service.AuthService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.bind.annotation.*;

/**
 * REST controller exposing authentication endpoints.
 *
 * <ul>
 *   <li>POST /api/auth/register – register a new account</li>
 *   <li>POST /api/auth/login    – authenticate with email/username + password</li>
 *   <li>GET  /api/auth/me       – return the current user's profile</li>
 *   <li>POST /api/auth/logout   – invalidate the session</li>
 * </ul>
 */
@RestController
@RequestMapping("/api/auth")
public class AuthController {

    private final AuthService authService;

    public AuthController(AuthService authService) {
        this.authService = authService;
    }

    /**
     * Register a new local user account.
     * Returns 201 Created on success, 400 Bad Request for validation failures.
     */
    @PostMapping("/register")
    public ResponseEntity<ApiResponse<UserResponse>> register(
            @Valid @RequestBody RegisterRequest request) {

        UserResponse user = authService.register(request);
        return ResponseEntity
                .status(HttpStatus.CREATED)
                .body(ApiResponse.ok("Registration successful. Please log in.", user));
    }

    /**
     * Authenticate with email/username and password.
     * Passes both request and response to AuthService so the SecurityContext
     * can be saved into the HTTP session before the response is written.
     * Returns the user profile and sets a JSESSIONID session cookie.
     */
    @PostMapping("/login")
    public ResponseEntity<ApiResponse<UserResponse>> login(
            @Valid @RequestBody LoginRequest request,
            HttpServletRequest httpRequest,
            HttpServletResponse httpResponse) {

        UserResponse user = authService.login(request, httpRequest, httpResponse);
        return ResponseEntity.ok(ApiResponse.ok("Login successful", user));
    }

    /**
     * Return the currently authenticated user's profile.
     * Returns 401 if the session is not authenticated (handled by SecurityConfig entry point).
     */
    @GetMapping("/me")
    public ResponseEntity<ApiResponse<UserResponse>> me() {
        UserResponse user = authService.getCurrentUser();
        return ResponseEntity.ok(ApiResponse.ok("User profile retrieved", user));
    }

    /**
     * Logout by invalidating the HTTP session and clearing the SecurityContext.
     */
    @PostMapping("/logout")
    public ResponseEntity<ApiResponse<Void>> logout(HttpServletRequest request) {
        // Clear the security context from the current thread
        SecurityContextHolder.clearContext();
        // Invalidate the HTTP session (removes JSESSIONID from server)
        HttpSession session = request.getSession(false);
        if (session != null) {
            session.invalidate();
        }
        return ResponseEntity.ok(ApiResponse.ok("Logged out successfully"));
    }
}
