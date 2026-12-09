package com.dineflow.system;

import com.dineflow.common.ApiResponse;
import com.dineflow.security.LoginUser;
import com.dineflow.system.entity.SysConfig;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/admin/sys-configs")
@PreAuthorize("hasRole('OWNER')")
@RequiredArgsConstructor
public class SysConfigController {

    private final SysConfigService sysConfigService;

    @GetMapping
    public ApiResponse<List<SysConfig>> list() {
        return ApiResponse.ok(sysConfigService.list());
    }

    @PutMapping("/{key}")
    public ApiResponse<SysConfig> update(@PathVariable String key,
                                         @Valid @RequestBody ConfigValueRequest request,
                                         @AuthenticationPrincipal LoginUser current) {
        return ApiResponse.ok(sysConfigService.update(key, request.value(), current));
    }

    public record ConfigValueRequest(@NotBlank(message = "参数值不能为空") String value) {
    }
}
