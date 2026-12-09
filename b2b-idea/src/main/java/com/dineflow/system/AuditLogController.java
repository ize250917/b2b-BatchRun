package com.dineflow.system;

import com.dineflow.common.ApiResponse;
import com.dineflow.common.BizException;
import com.dineflow.common.PageQuery;
import com.dineflow.common.PageResult;
import com.dineflow.system.entity.AuditLog;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.format.DateTimeParseException;

@RestController
@RequestMapping("/api/admin/audit-logs")
@PreAuthorize("hasRole('OWNER')")
@RequiredArgsConstructor
public class AuditLogController {

    private final AuditService auditService;

    @GetMapping
    public ApiResponse<PageResult<AuditLog>> list(@RequestParam(required = false) Long operatorId,
                                                  @RequestParam(required = false) String action,
                                                  @RequestParam(required = false) String from,
                                                  @RequestParam(required = false) String to,
                                                  PageQuery pageQuery) {
        return ApiResponse.ok(auditService.query(
                operatorId, action, parseFrom(from), parseTo(to), pageQuery));
    }

    private LocalDateTime parseFrom(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        String text = value.trim();
        try {
            return text.length() == 10
                    ? LocalDate.parse(text).atStartOfDay()
                    : LocalDateTime.parse(text.replace(' ', 'T'));
        } catch (DateTimeParseException ex) {
            throw new BizException(HttpStatus.BAD_REQUEST, "时间格式不正确");
        }
    }

    private LocalDateTime parseTo(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        String text = value.trim();
        try {
            return text.length() == 10
                    ? LocalDate.parse(text).atTime(LocalTime.MAX)
                    : LocalDateTime.parse(text.replace(' ', 'T'));
        } catch (DateTimeParseException ex) {
            throw new BizException(HttpStatus.BAD_REQUEST, "时间格式不正确");
        }
    }
}
