package com.college.doccategorization.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * Validated request parameters for the keyword search endpoint.
 *
 * <p>Bound from HTTP query parameters by the search controller.
 * Spring Validation is applied before the service layer is reached.</p>
 */
public class DocumentSearchRequest {

    @NotBlank(message = "Search keyword must not be blank")
    @Size(min = 2, max = 200, message = "Keyword must be between 2 and 200 characters")
    private String keyword;

    /** Optional department filter. When null/empty, all departments are searched. */
    @Size(max = 256, message = "Department name must not exceed 256 characters")
    private String department;

    @Min(value = 0, message = "Page index must be 0 or greater")
    private int page = 0;

    @Min(value = 1, message = "Page size must be at least 1")
    @Max(value = 50, message = "Page size must not exceed 50")
    private int size = 10;

    // -------------------------------------------------------------------------
    // Getters and setters
    // -------------------------------------------------------------------------

    public String getKeyword() { return keyword; }
    public void setKeyword(String keyword) { this.keyword = keyword; }

    public String getDepartment() { return department; }
    public void setDepartment(String department) {
        this.department = (department != null && department.isBlank()) ? null : department;
    }

    public int getPage() { return page; }
    public void setPage(int page) { this.page = page; }

    public int getSize() { return size; }
    public void setSize(int size) { this.size = size; }
}
