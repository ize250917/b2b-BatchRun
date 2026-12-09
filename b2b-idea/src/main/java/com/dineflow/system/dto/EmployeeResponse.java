package com.dineflow.system.dto;

import com.dineflow.system.entity.Employee;

import java.time.LocalDateTime;

/**
 * Employee view without the password hash.
 */
public record EmployeeResponse(Long id, String name, String username, String phone, String role,
                               String status, Boolean mustChangePassword, LocalDateTime createdAt) {

    public static EmployeeResponse from(Employee employee) {
        return new EmployeeResponse(employee.getId(), employee.getName(), employee.getUsername(),
                employee.getPhone(), employee.getRole(), employee.getStatus(),
                employee.getMustChangePassword(), employee.getCreatedAt());
    }
}
