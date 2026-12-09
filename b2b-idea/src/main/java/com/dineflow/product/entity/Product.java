/**
 * 文件：Product.java
 * 模块：product（商品/库存管理）
 * 作用：商品的持久化实体，对应数据库表 product，承载商品的分类、基本信息、订购约束、
 *       价格、库存与上下架状态等核心字段。
 * 主要内容：
 *   - 基础信息：name、barcode、imageUrl、unit、spec；
 *   - 订购约束：conversionRate、minOrderQty、stepQty；
 *   - 物流属性：boxWeightKg、boxVolumeM3；
 *   - 价格与库存：basePrice、stock、warningThreshold；
 *   - 状态与时间：status、createdAt。
 * 依赖：无。
 * 被谁使用：ProductService、StockService、ProductMapper、ProductResponse 等。
 */
package com.dineflow.product.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 商品实体，对应数据库表 product。
 * 使用 MyBatis-Plus 注解完成表映射，主键自增。
 */
@Data
@TableName("product")
public class Product {

    /** 主键，自增，对应列 id */
    @TableId(type = IdType.AUTO)
    private Long id;

    /** 所属分类 ID，对应列 category_id，关联 product_category.id */
    private Long categoryId;

    /** 商品名称，对应列 name */
    private String name;

    /** 商品条码，对应列 barcode */
    private String barcode;

    /** 商品图片 URL，对应列 image_url */
    private String imageUrl;

    /** 计量单位（如"箱""瓶"），对应列 unit */
    private String unit;

    /** 规格描述，对应列 spec */
    private String spec;

    /** 换算率（1 大单位换算为多少最小单位），对应列 conversion_rate；须大于等于 1 */
    private Integer conversionRate;

    /** 起订量，对应列 min_order_qty；须大于等于 1 */
    private Integer minOrderQty;

    /** 订购步长（下单数量按该步长递增），对应列 step_qty；须大于等于 1 */
    private Integer stepQty;

    /** 单箱重量（单位：千克），对应列 box_weight_kg */
    private BigDecimal boxWeightKg;

    /** 单箱体积（单位：立方米），对应列 box_volume_m3 */
    private BigDecimal boxVolumeM3;

    /** 当量系数：小件=1、标准箱=3、大件=8，对应列 equivalent_factor */
    private BigDecimal equivalentFactor;

    /** 基准价（单位：元），对应列 base_price */
    private BigDecimal basePrice;

    /** 当前库存，对应列 stock；须大于等于 0 */
    private Integer stock;

    /** 库存预警阈值，对应列 warning_threshold；库存小于等于该值时视为低库存 */
    private Integer warningThreshold;

    /** 上下架状态，对应列 status；取值 ProductStatus（ON_SALE/OFF_SALE） */
    private String status;

    /** 创建时间，对应列 created_at */
    private LocalDateTime createdAt;
}
