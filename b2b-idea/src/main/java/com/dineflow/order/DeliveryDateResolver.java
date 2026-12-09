package com.dineflow.order;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.dineflow.system.entity.SysConfig;
import com.dineflow.system.mapper.SysConfigMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.time.LocalDate;
import java.time.LocalTime;
import java.time.format.DateTimeParseException;

/**
 * 根据 sys_config.cutoff_time 计算配送日期：
 * 截单前下单送明天，截单后下单送后天。配置缺失或格式错误时退回 23:59。
 */
@Component
@RequiredArgsConstructor
public class DeliveryDateResolver {

    private static final LocalTime DEFAULT_CUTOFF = LocalTime.of(23, 59);

    private final SysConfigMapper sysConfigMapper;

    public LocalDate resolve() {
        LocalTime cutoff = DEFAULT_CUTOFF;
        SysConfig config = sysConfigMapper.selectOne(new LambdaQueryWrapper<SysConfig>()
                .eq(SysConfig::getConfigKey, "cutoff_time"));
        if (config != null && config.getConfigValue() != null) {
            try {
                cutoff = LocalTime.parse(config.getConfigValue().trim());
            } catch (DateTimeParseException ignored) {
                // 配置写错不要让下单失败，退回默认截单时间
            }
        }
        LocalDate today = LocalDate.now();
        return LocalTime.now().isBefore(cutoff) ? today.plusDays(1) : today.plusDays(2);
    }
}
