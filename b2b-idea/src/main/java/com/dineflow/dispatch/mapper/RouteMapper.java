/**
 * 文件：RouteMapper.java
 * 模块：dispatch（调度管理）
 * 作用：路线结果表 route 的 MyBatis-Plus 数据访问接口，继承 BaseMapper 后自动获得
 *       基础 CRUD 能力，无需额外自定义方法。
 * 被谁使用：DataSeeder。
 */
package com.dineflow.dispatch.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.dineflow.dispatch.entity.Route;

/**
 * 路线实体的 Mapper，对应数据库表 route。
 * 继承 BaseMapper<Route> 提供 selectById / selectList / insert / updateById / deleteById 等通用方法。
 */
public interface RouteMapper extends BaseMapper<Route> {
}
