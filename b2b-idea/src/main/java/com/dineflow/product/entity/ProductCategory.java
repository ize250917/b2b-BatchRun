/**
 * 文件：ProductCategory.java
 * 模块：product（商品/库存管理）
 * 作用：商品分类的持久化实体，对应数据库表 product_category，描述分类的层级关系
 *       （通过 parentId 指向父分类）、展示排序与启停状态。
 * 主要内容：
 *   - id：主键；
 *   - name：分类名称；
 *   - parentId：父分类 ID；
 *   - sort：排序值；
 *   - status：启用状态；
 *   - createdAt：创建时间。
 * 依赖：无。
 * 被谁使用：CategoryService、CategoryResponse、ProductCategoryMapper。
 */
package com.dineflow.product.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 商品分类实体，对应数据库表 product_category。
 * 使用 MyBatis-Plus 注解完成表映射，主键自增。
 */
@Data
@TableName("product_category")
public class ProductCategory {

    /** 主键，自增，对应列 id */
    @TableId(type = IdType.AUTO)
    private Long id;

    /** 分类名称，对应列 name */
    private String name;

    /** 父分类 ID，对应列 parent_id；为 null 表示顶级分类 */
    private Long parentId;

    /** 展示排序值，对应列 sort；值越小越靠前 */
    private Integer sort;

    /** 启用状态，对应列 status；取值 UserStatus（ENABLED/DISABLED） */
    private String status;

    /** 创建时间，对应列 created_at */
    private LocalDateTime createdAt;
}
