package com.college.doccategorization.dto;

import com.college.doccategorization.entity.User;
import java.time.LocalDateTime;

/**
 * Safe response DTO that exposes user information without sensitive fields.
 */
public class UserResponse {

    private Long id;
    private String fullName;
    private String username;
    private String email;
    private String role;
    private String authProvider;
    private LocalDateTime createdAt;

    // -------------------------------------------------------------------------
    // Static factory
    // -------------------------------------------------------------------------

    public static UserResponse from(User user) {
        UserResponse dto = new UserResponse();
        dto.id = user.getId();
        dto.fullName = user.getFullName();
        dto.username = user.getUsername();
        dto.email = user.getEmail();
        dto.role = user.getRole().name();
        dto.authProvider = user.getAuthProvider().name();
        dto.createdAt = user.getCreatedAt();
        return dto;
    }

    // Getters

    public Long getId() { return id; }
    public String getFullName() { return fullName; }
    public String getUsername() { return username; }
    public String getEmail() { return email; }
    public String getRole() { return role; }
    public String getAuthProvider() { return authProvider; }
    public LocalDateTime getCreatedAt() { return createdAt; }
}
