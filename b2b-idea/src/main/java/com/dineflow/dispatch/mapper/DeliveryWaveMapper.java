/**
 * 文件：DeliveryWaveMapper.java
 * 模块：dispatch（调度管理）
 * 作用：配送波次表 delivery_wave 的 MyBatis-Plus 数据访问接口，继承 BaseMapper 后
 *       自动获得基础 CRUD 能力，无需额外自定义方法。
 * 被谁使用：VehicleService、DataSeeder。
 */
package com.dineflow.dispatch.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.dineflow.dispatch.entity.DeliveryWave;

/**
 * 配送波次实体的 Mapper，对应数据库表 delivery_wave。
 * 继承 BaseMapper<DeliveryWave> 提供 selectById / selectList / insert / updateById / deleteById 等通用方法。
 */
public interface DeliveryWaveMapper extends BaseMapper<DeliveryWave> {
}
