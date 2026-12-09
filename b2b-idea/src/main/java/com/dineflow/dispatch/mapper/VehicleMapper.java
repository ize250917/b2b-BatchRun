/**
 * 文件：VehicleMapper.java
 * 模块：dispatch（调度管理）
 * 作用：车辆表 vehicle 的 MyBatis-Plus 数据访问接口，继承 BaseMapper 后自动获得
 *       基础 CRUD 能力，无需额外自定义方法。
 * 被谁使用：VehicleService、RegionService、DataSeeder。
 */
package com.dineflow.dispatch.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.dineflow.dispatch.entity.Vehicle;

/**
 * 车辆实体的 Mapper，对应数据库表 vehicle。
 * 继承 BaseMapper<Vehicle> 提供 selectById / selectList / insert / updateById / deleteById 等通用方法。
 */
public interface VehicleMapper extends BaseMapper<Vehicle> {
}
