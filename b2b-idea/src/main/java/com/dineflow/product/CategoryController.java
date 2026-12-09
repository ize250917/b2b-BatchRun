/**
 * 文件：CategoryController.java
 * 模块：product（商品/库存管理）
 * 作用：商品分类的管理接口，对外提供分类的查询、新增、修改、启停与删除等 REST 端点。
 * 主要内容：
 *   - list：查询全部分类；
 *   - create：新建分类；
 *   - update：更新分类；
 *   - updateStatus：启用/停用分类；
 *   - delete：删除分类；
 *   - StatusRequest：分类状态请求体。
 * 依赖：CategoryService、CategoryRequest、CategoryResponse。
 * 被谁使用：前端管理端（商品分类页）。
 */
package com.dineflow.product;

import com.dineflow.common.ApiResponse;
import com.dineflow.product.dto.CategoryRequest;
import com.dineflow.product.dto.CategoryResponse;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * 商品分类控制器。
 * 路由前缀：/api/admin/product-categories；仅 OWNER、DISPATCHER 角色可访问。
 */
@RestController
@RequestMapping("/api/admin/product-categories")
@PreAuthorize("hasAnyRole('OWNER','DISPATCHER')")
@RequiredArgsConstructor
public class CategoryController {

    private final CategoryService categoryService;

    /** 查询全部分类（平铺，按 sort、id 升序）。 */
    @GetMapping
    public ApiResponse<List<CategoryResponse>> list() {
        return ApiResponse.ok(categoryService.list());
    }

    /** 新建分类。 */
    @PostMapping
    public ApiResponse<CategoryResponse> create(@RequestBody CategoryRequest request) {
        return ApiResponse.ok(categoryService.create(request));
    }

    /** 更新分类，仅非空字段会被应用。 */
    @PutMapping("/{id}")
    public ApiResponse<CategoryResponse> update(@PathVariable Long id,
                                                @RequestBody CategoryRequest request) {
        return ApiResponse.ok(categoryService.update(id, request));
    }

    /** 启用/停用分类。 */
    @PatchMapping("/{id}/status")
    public ApiResponse<CategoryResponse> updateStatus(@PathVariable Long id,
                                                      @Valid @RequestBody StatusRequest request) {
        return ApiResponse.ok(categoryService.updateStatus(id, request.status()));
    }

    /** 删除分类（分类下存在商品时会被拒绝）。 */
    @DeleteMapping("/{id}")
    public ApiResponse<Void> delete(@PathVariable Long id) {
        categoryService.delete(id);
        return ApiResponse.ok();
    }

    /** 分类状态请求体，status 为必填。 */
    public record StatusRequest(@NotBlank(message = "状态不能为空") String status) {
    }
}
