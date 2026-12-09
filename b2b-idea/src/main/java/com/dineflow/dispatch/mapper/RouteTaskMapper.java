/**
 * 文件：RouteTaskMapper.java
 * 模块：dispatch（调度管理）
 * 作用：路线计算任务表 route_task 的 MyBatis-Plus 数据访问接口，继承 BaseMapper 后
 *       自动获得基础 CRUD 能力，无需额外自定义方法。
 * 被谁使用：暂无业务服务直接调用。
 */
package com.dineflow.dispatch.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.dineflow.dispatch.entity.RouteTask;

/**
 * 路线计算任务实体的 Mapper，对应数据库表 route_task。
 * 继承 BaseMapper<RouteTask> 提供 selectById / selectList / insert / updateById / deleteById 等通用方法。
 */
public interface RouteTaskMapper extends BaseMapper<RouteTask> {
}
