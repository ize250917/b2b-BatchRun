/**
 * 文件：CustomerPrice.java
 * 模块：customer（客户/地址/专属价）
 * 作用：定义客户专属价实体，对应数据库表 customer_price。
 *       同一客户 + 商品唯一，记录该客户对某商品的专属价；无记录时回落商品基础价。
 * 主要内容：
 *   - CustomerPrice：客户专属价实体，含客户、商品、价格。
 * 约定：price 保留 2 位小数、不能为负；customer_id + product_id 有唯一约束 uk_customer_price。
 * 被谁使用：CustomerPriceService、CustomerPriceMapper、DataSeeder。
 */
package com.dineflow.customer.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 客户专属价实体，对应表 customer_price。
 * 同一客户对同一商品只有一条专属价记录（customer_id + product_id 唯一），
 * 没有记录的客户/商品组合，下单时回落商品基础价 base_price。
 */
@Data
@TableName("customer_price")
public class CustomerPrice {

    /**
     * 主键，自增，对应列 id。
     */
    @TableId(type = IdType.AUTO)
    private Long id;

    /**
     * 客户 id，对应列 customer_id。
     */
    private Long customerId;

    /**
     * 商品 id，对应列 product_id。
     */
    private Long productId;

    /**
     * 专属价，保留 2 位小数，对应列 price。
     */
    private BigDecimal price;

    /**
     * 创建时间，对应列 created_at。
     */
    private LocalDateTime createdAt;
}
