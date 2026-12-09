/**
 * 文件：WaveOrderMapper.java
 * 模块：dispatch（调度管理）
 * 作用：波次订单关联表 wave_order 的 MyBatis-Plus 数据访问接口，继承 BaseMapper 后
 *       自动获得基础 CRUD 能力，无需额外自定义方法。
 * 被谁使用：DataSeeder。
 */
package com.dineflow.dispatch.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.dineflow.dispatch.entity.WaveOrder;

/**
 * 波次订单关联实体的 Mapper，对应数据库表 wave_order。
 * 继承 BaseMapper<WaveOrder> 提供 selectById / selectList / insert / updateById / deleteById 等通用方法。
 */
public interface WaveOrderMapper extends BaseMapper<WaveOrder> {
}
