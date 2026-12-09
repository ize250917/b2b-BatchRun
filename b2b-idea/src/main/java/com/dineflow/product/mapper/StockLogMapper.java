/**
 * 文件：StockLogMapper.java
 * 模块：product（商品/库存管理）
 * 作用：库存流水表 stock_log 的 MyBatis-Plus 数据访问接口。
 * 主要内容：
 *   - 继承 BaseMapper&lt;StockLog&gt;，获得通用 CRUD 能力，无自定义方法。
 * 依赖：无。
 * 被谁使用：StockService。
 */
package com.dineflow.product.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.dineflow.product.entity.StockLog;

/**
 * 库存流水 Mapper，对应实体 StockLog 与表 stock_log。
 * 仅继承 BaseMapper 提供通用 CRUD，无自定义 SQL。
 */
public interface StockLogMapper extends BaseMapper<StockLog> {
}
