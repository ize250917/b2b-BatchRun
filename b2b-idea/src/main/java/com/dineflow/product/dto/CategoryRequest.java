/**
 * 文件：CategoryRequest.java
 * 模块：product（商品/库存管理）
 * 作用：新建/修改商品分类的请求体。
 * 主要内容：
 *   - parentId：父分类 ID；
 *   - name：分类名称；
 *   - sort：排序值；
 *   - status：启用状态。
 * 依赖：无。
 * 被谁使用：CategoryController、CategoryService。
 */
package com.dineflow.product.dto;

/**
 * 商品分类新建/修改请求体。修改时仅非 null 字段会被应用。
 *
 * @param parentId 父分类 ID，可为 null（表示顶级分类）
 * @param name     分类名称，新建时必填
 * @param sort     展示排序值，null 时按 0 处理
 * @param status   启用状态，取值 UserStatus（ENABLED/DISABLED），空时默认 ENABLED
 */
public record CategoryRequest(Long parentId, String name, Integer sort, String status) {
}
