package com.dineflow.system;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.dineflow.common.BizException;
import com.dineflow.common.enums.AuditAction;
import com.dineflow.security.LoginUser;
import com.dineflow.system.entity.SysConfig;
import com.dineflow.system.mapper.SysConfigMapper;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

@Service
@RequiredArgsConstructor
public class SysConfigService {

    private final SysConfigMapper sysConfigMapper;
    private final AuditService auditService;
    private final ObjectMapper objectMapper;

    @Transactional(readOnly = true)
    public List<SysConfig> list() {
        return sysConfigMapper.selectList(new LambdaQueryWrapper<SysConfig>()
                .orderByAsc(SysConfig::getId));
    }

    /**
     * Updates only the value of the config identified by its business key and records
     * a {@code CONFIG_UPDATE} audit entry.
     */
    @Transactional
    public SysConfig update(String configKey, String value, LoginUser current) {
        SysConfig config = sysConfigMapper.selectOne(new LambdaQueryWrapper<SysConfig>()
                .eq(SysConfig::getConfigKey, configKey));
        if (config == null) {
            throw new BizException(HttpStatus.NOT_FOUND, "系统参数不存在");
        }
        String beforeValue = valueJson(config.getConfigValue());
        config.setConfigValue(value);
        config.setUpdatedAt(LocalDateTime.now());
        sysConfigMapper.updateById(config);
        auditService.log(current.userId(), AuditAction.CONFIG_UPDATE.name(), "sys_config",
                config.getId(), beforeValue, valueJson(value), "修改系统参数：" + configKey);
        return config;
    }

    private String valueJson(String value) {
        try {
            return objectMapper.writeValueAsString(Map.of("value", value == null ? "" : value));
        } catch (JsonProcessingException ex) {
            throw new IllegalStateException("系统参数序列化失败", ex);
        }
    }
}
