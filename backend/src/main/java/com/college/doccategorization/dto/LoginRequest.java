package com.college.doccategorization.dto;

import jakarta.validation.constraints.NotBlank;

/**
 * Request payload for POST /api/auth/login.
 * The identifier field accepts either an email address or a username.
 */
public class LoginRequest {

    @NotBlank(message = "Email or username is required")
    private String identifier;

    @NotBlank(message = "Password is required")
    private String password;

    // Getters and Setters

    public String getIdentifier() { return identifier; }
    public void setIdentifier(String identifier) { this.identifier = identifier; }

    public String getPassword() { return password; }
    public void setPassword(String password) { this.password = password; }
}
