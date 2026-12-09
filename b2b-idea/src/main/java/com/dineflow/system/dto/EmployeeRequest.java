package com.dineflow.system.dto;

/**
 * Create/update payload for an employee. Password is never accepted here: new and reset
 * accounts always start with the fixed default password {@code 123456}.
 */
public record EmployeeRequest(String name, String username, String phone, String role, String status) {
}
