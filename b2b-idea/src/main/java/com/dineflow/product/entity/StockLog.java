/**
 * 文件：StockLog.java
 * 模块：product（商品/库存管理）
 * 作用：库存变动流水实体，对应数据库表 stock_log，记录每次库存变动的商品、前后库存、
 *       变动量、类型、原因、关联单据与操作人，形成可追溯的库存台账。
 * 主要内容：
 *   - productId：商品 ID；
 *   - beforeStock / afterStock / delta：变动前后库存与变动量；
 *   - type / reason / relatedNo：变动类型、原因与关联单据号；
 *   - operatorId / createdAt：操作人与时间。
 * 依赖：无。
 * 被谁使用：StockService、StockLogResponse、StockLogMapper。
 */
package com.dineflow.product.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 库存变动流水实体，对应数据库表 stock_log。
 * 使用 MyBatis-Plus 注解完成表映射，主键自增。
 */
@Data
@TableName("stock_log")
public class StockLog {

    /** 主键，自增，对应列 id */
    @TableId(type = IdType.AUTO)
    private Long id;

    /** 商品 ID，对应列 product_id，关联 product.id */
    private Long productId;

    /** 变动前库存，对应列 before_stock */
    private Integer beforeStock;

    /** 变动后库存，对应列 after_stock */
    private Integer afterStock;

    /** 库存变动量，对应列 delta；正数入库、负数出库 */
    private Integer delta;

    /** 变动类型，对应列 type；取值 StockChangeType（ORDER/CANCEL/ADJUST/REPLENISH） */
    private String type;

    /** 变动原因，对应列 reason */
    private String reason;

    /** 关联单据号（如订单号），对应列 related_no；可为 null */
    private String relatedNo;

    /** 操作人 ID（员工），对应列 operator_id；可为 null */
    private Long operatorId;

    /** 创建时间，对应列 created_at */
    private LocalDateTime createdAt;
}
