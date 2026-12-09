/**
 * 文件：CartItem.java
 * 模块：order（订单模块）
 * 作用：购物车条目实体，对应数据库表 cart_item，记录某位客户将某件商品加入购物车后的
 *       拟购买数量与勾选状态，是订单正式生成之前的临时购物数据。
 * 主要内容：
 *   - 字段：客户 ID、商品 ID、购买数量、是否勾选、创建时间。
 * 依赖：无。
 * 被谁使用：当前仅有 CartItemMapper 通过 MyBatis-Plus 映射，暂无业务层引用（购物车功能预留）。
 */
package com.dineflow.order.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 购物车条目实体，映射数据库表 cart_item。
 *
 * <p>一条记录表示「某客户」将「某商品」加入购物车，保存拟购买数量（按箱）以及是否勾选，
 * 供前端购物车页面展示，并在下单时批量转换为订单明细。</p>
 */
@Data
@TableName("cart_item")
public class CartItem {

    /** 主键，自增，对应列 id */
    @TableId(type = IdType.AUTO)
    private Long id;

    /** 客户 ID，对应列 customer_id，关联客户表 */
    private Long customerId;

    /** 商品 ID，对应列 product_id，关联商品表 */
    private Long productId;

    /** 购买数量（按箱），对应列 quantity */
    private Integer quantity;

    /** 是否勾选（true 表示参与下单），对应列 checked */
    private Boolean checked;

    /** 创建时间，对应列 created_at */
    private LocalDateTime createdAt;
}
