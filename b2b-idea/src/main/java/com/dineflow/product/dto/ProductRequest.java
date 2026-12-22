/**
 * 文件：ProductRequest.java
 * 模块：product（商品/库存管理）
 * 作用：新建/修改商品的请求体，涵盖商品基础信息、订购约束、物流属性、价格与库存等字段。
 * 主要内容：
 *   - 基础信息：name、barcode、imageUrl、unit、spec；
 *   - 订购约束：conversionRate、minOrderQty、stepQty；
 *   - 物流属性：boxWeightKg、boxVolumeM3；
 *   - 价格与库存：basePrice、stock、warningThreshold；
 *   - 状态：status。
 * 依赖：无。
 * 被谁使用：ProductController、ProductService。
 */
package com.dineflow.product.dto;

import java.math.BigDecimal;

/**
 * 商品新建/修改请求体。修改时仅非 null 字段会被应用（库存字段除外，须走库存调整接口）。
 *
 * @param categoryId      所属分类 ID，新建时必填
 * @param name            商品名称，新建时必填
 * @param barcode         商品条码
 * @param imageUrl        商品图片 URL
 * @param unit            计量单位
 * @param spec            规格描述
 * @param conversionRate  换算率，须大于等于 1，null 时默认 1
 * @param minOrderQty     起订量，须大于等于 1，null 时默认 1
 * @param stepQty         订购步长，须大于等于 1，null 时默认 1
 * @param boxWeightKg     单箱重量（千克），null 时默认 0
 * @param boxVolumeM3     单箱体积（立方米），null 时默认 0
 * @param basePrice       基准价（元），null 时默认 0
 * @param stock           初始库存，null 时默认 0；修改时禁止通过本字段变更
 * @param warningThreshold 库存预警阈值，null 时默认 0
 * @param status          上下架状态，取值 ProductStatus（ON_SALE/OFF_SALE），空时默认 ON_SALE
 * @param equivalentFactor 当量系数，须大于 0，null 时默认 1
 */
public record ProductRequest(Long categoryId, String name, String barcode, String imageUrl,
                             String unit, String spec, Integer conversionRate, Integer minOrderQty,
                             Integer stepQty, BigDecimal boxWeightKg, BigDecimal boxVolumeM3,
                             BigDecimal basePrice, Integer stock, Integer warningThreshold,
                             String status, BigDecimal equivalentFactor) {
}
