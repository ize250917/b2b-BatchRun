package com.dineflow.system;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.dineflow.common.PageQuery;
import com.dineflow.common.PageResult;
import com.dineflow.system.entity.AuditLog;
import com.dineflow.system.mapper.AuditLogMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.context.request.RequestAttributes;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

import java.time.LocalDateTime;
import java.util.Locale;

@Service
@RequiredArgsConstructor
public class AuditService {

    private final AuditLogMapper auditLogMapper;

    /**
     * Appends one audit trail row. {@code beforeJson}/{@code afterJson} are opaque JSON strings.
     */
    @Transactional
    public void log(Long operatorId, String action, String entity, Long targetId,
                    String beforeJson, String afterJson, String reason) {
        AuditLog auditLog = new AuditLog();
        auditLog.setOperatorId(operatorId);
        auditLog.setAction(action);
        auditLog.setEntity(entity);
        auditLog.setTargetId(targetId);
        auditLog.setBeforeValue(beforeJson);
        auditLog.setAfterValue(afterJson);
        auditLog.setReason(reason);
        auditLog.setIp(currentIp());
        auditLog.setCreatedAt(LocalDateTime.now());
        auditLogMapper.insert(auditLog);
    }

    /**
     * Paginated audit trail filtered by operator, action and an inclusive time range,
     * newest first.
     */
    @Transactional(readOnly = true)
    public PageResult<AuditLog> query(Long operatorId, String action, LocalDateTime from,
                                      LocalDateTime to, PageQuery pageQuery) {
        pageQuery.normalize();
        String normalizedAction = action == null || action.isBlank()
                ? null
                : action.trim().toUpperCase(Locale.ROOT);
        LambdaQueryWrapper<AuditLog> wrapper = new LambdaQueryWrapper<AuditLog>()
                .eq(operatorId != null, AuditLog::getOperatorId, operatorId)
                .eq(normalizedAction != null, AuditLog::getAction, normalizedAction)
                .ge(from != null, AuditLog::getCreatedAt, from)
                .le(to != null, AuditLog::getCreatedAt, to)
                .orderByDesc(AuditLog::getCreatedAt)
                .orderByDesc(AuditLog::getId);
        Page<AuditLog> result = auditLogMapper.selectPage(
                new Page<>(pageQuery.getPage(), pageQuery.getSize()), wrapper);
        return new PageResult<>(pageQuery.getPage(), pageQuery.getSize(),
                result.getTotal(), result.getRecords());
    }

    private String currentIp() {
        RequestAttributes attributes = RequestContextHolder.getRequestAttributes();
        if (attributes instanceof ServletRequestAttributes servletAttributes) {
            return servletAttributes.getRequest().getRemoteAddr();
        }
        return null;
    }
}
