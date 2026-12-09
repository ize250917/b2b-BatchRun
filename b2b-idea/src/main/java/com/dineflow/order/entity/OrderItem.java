/**
 * 文件：OrderItem.java
 * 模块：order（订单模块）
 * 作用：订单明细实体，对应数据库表 order_item，一条订单可包含多条明细，每条明细对应一件商品，
 *       并冗余保存商品名称、成交单价、规格快照，避免商品信息后续变更影响历史订单。
 * 主要内容：
 *   - 字段：所属订单、商品关联、名称/单价/规格快照、购买数量、明细金额、单箱重量与体积。
 * 依赖：无。
 * 被谁使用：DataSeeder（种子数据）；暂无独立 Service/Controller 引用。
 */
package com.dineflow.order.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.math.BigDecimal;

/**
 * 订单明细实体，映射数据库表 order_item。
 *
 * <p>记录订单中某一商品行的成交信息，商品名称、单价、规格均以快照形式保存，
 * 金额 = 成交单价 × 数量。</p>
 */
@Data
@TableName("order_item")
public class OrderItem {

    /** 主键，自增，对应列 id */
    @TableId(type = IdType.AUTO)
    private Long id;

    /** 所属订单 ID，对应列 order_id，关联订单表 */
    private Long orderId;

    /** 商品 ID，对应列 product_id，关联商品表 */
    private Long productId;

    /** 商品名称快照，对应列 product_name_snapshot */
    private String productNameSnapshot;

    /** 成交单价快照（元/箱），对应列 unit_price_snapshot，可能为客户专属价 */
    private BigDecimal unitPriceSnapshot;

    /** 商品规格快照，对应列 spec_snapshot */
    private String specSnapshot;

    /** 购买数量（箱），对应列 quantity */
    private Integer quantity;

    /** 明细金额（元），对应列 amount，等于单价 × 数量 */
    private BigDecimal amount;

    /** 单箱重量（kg），对应列 box_weight_kg，下单时冗余保存 */
    private BigDecimal boxWeightKg;

    /** 单箱体积（m³），对应列 box_volume_m3，下单时冗余保存 */
    private BigDecimal boxVolumeM3;

    /** 当量系数快照，对应列 equivalent_factor */
    private BigDecimal equivalentFactor;

    /** 明细当量小计，对应列 equivalent_total */
    private BigDecimal equivalentTotal;
}
