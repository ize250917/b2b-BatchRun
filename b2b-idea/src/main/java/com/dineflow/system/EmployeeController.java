package com.dineflow.system;

import com.dineflow.common.ApiResponse;
import com.dineflow.common.PageResult;
import com.dineflow.security.LoginUser;
import com.dineflow.system.dto.EmployeeQuery;
import com.dineflow.system.dto.EmployeeRequest;
import com.dineflow.system.dto.EmployeeResponse;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/admin/employees")
@PreAuthorize("hasRole('OWNER')")
@RequiredArgsConstructor
public class EmployeeController {

    private final EmployeeService employeeService;

    @GetMapping
    public ApiResponse<PageResult<EmployeeResponse>> list(@ModelAttribute EmployeeQuery query) {
        return ApiResponse.ok(employeeService.list(query));
    }

    @PostMapping
    public ApiResponse<EmployeeResponse> create(@RequestBody EmployeeRequest request) {
        return ApiResponse.ok(employeeService.create(request));
    }

    @PutMapping("/{id}")
    public ApiResponse<EmployeeResponse> update(@PathVariable Long id,
                                                @RequestBody EmployeeRequest request,
                                                @AuthenticationPrincipal LoginUser current) {
        return ApiResponse.ok(employeeService.update(id, request, current));
    }

    @PatchMapping("/{id}/status")
    public ApiResponse<EmployeeResponse> updateStatus(@PathVariable Long id,
                                                      @Valid @RequestBody StatusRequest request,
                                                      @AuthenticationPrincipal LoginUser current) {
        return ApiResponse.ok(employeeService.updateStatus(id, request.status(), current));
    }

    @PostMapping("/{id}/reset-password")
    public ApiResponse<Void> resetPassword(@PathVariable Long id) {
        employeeService.resetPassword(id);
        return ApiResponse.ok();
    }

    public record StatusRequest(@NotBlank(message = "状态不能为空") String status) {
    }
}
