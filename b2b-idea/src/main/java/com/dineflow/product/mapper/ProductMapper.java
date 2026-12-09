/**
 * 文件：ProductMapper.java
 * 模块：product（商品/库存管理）
 * 作用：商品表 product 的 MyBatis-Plus 数据访问接口，提供商品通用 CRUD 与原子库存变更能力。
 * 主要内容：
 *   - 继承 BaseMapper&lt;Product&gt;，获得通用 CRUD 能力；
 *   - updateStock：原子地增减库存，并带非负约束。
 * 依赖：无。
 * 被谁使用：ProductService、StockService、CategoryService。
 */
package com.dineflow.product.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.dineflow.product.entity.Product;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Update;

/**
 * 商品 Mapper，对应实体 Product 与表 product。
 */
public interface ProductMapper extends BaseMapper<Product> {

    /**
     * 原子地给商品库存加上 delta。WHERE 子句中的 stock + delta &gt;= 0 守卫保证库存不会被扣成负数；
     * 返回 0 表示商品不存在或库存不足。
     *
     * @param id    商品 ID
     * @param delta 库存变动量（正数入库、负数出库）
     * @return 受影响的记录行数（0 或 1）
     */
    @Update("UPDATE product SET stock = stock + #{delta} "
            + "WHERE id = #{id} AND stock + #{delta} >= 0")
    int updateStock(@Param("id") Long id, @Param("delta") int delta);
}
