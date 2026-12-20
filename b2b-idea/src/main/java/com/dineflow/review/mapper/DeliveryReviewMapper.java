/**
 * 文件：DeliveryReviewMapper.java
 * 模块：review（评价模块）
 * 作用：配送评价的 MyBatis-Plus Mapper，对应实体 DeliveryReview 与数据库表 delivery_review，
 *       通过继承 BaseMapper 提供评价表的通用增删改查能力。
 * 主要内容：
 *   - 继承 BaseMapper&lt;DeliveryReview&gt;，无自定义方法。
 * 依赖：DeliveryReview 实体。
 * 被谁使用：ReviewService、测试 ReviewTest。
 */
package com.dineflow.review.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.dineflow.review.entity.DeliveryReview;

/**
 * 配送评价 Mapper。
 *
 * <p>继承 {@link BaseMapper}，拥有针对 delivery_review 表的通用 CRUD，无需手写 SQL。</p>
 */
public interface DeliveryReviewMapper extends BaseMapper<DeliveryReview> {
}
