/**
 * 文件：ProductController.java
 * 模块：product（商品/库存管理）
 * 作用：商品的管理接口，提供商品的分页查询、详情、新增、修改、上下架、复制与批量操作等 REST 端点。
 * 主要内容：
 *   - list：分页查询商品；
 *   - detail：查询单个商品；
 *   - create：新建商品；
 *   - update：更新商品；
 *   - updateStatus：上架/下架商品；
 *   - copy：复制商品；
 *   - batch：批量改价/改分类/上下架；
 *   - StatusRequest、BatchRequest：请求体 record。
 * 依赖：ProductService、ProductQuery、ProductRequest、ProductResponse。
 * 被谁使用：前端管理端（商品页）。
 */
package com.dineflow.product;

import com.dineflow.common.ApiResponse;
import com.dineflow.common.PageResult;
import com.dineflow.product.dto.ProductQuery;
import com.dineflow.product.dto.ProductRequest;
import com.dineflow.product.dto.ProductResponse;
import com.dineflow.security.LoginUser;
import com.fasterxml.jackson.databind.JsonNode;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/admin/products")
@PreAuthorize("hasAnyRole('OWNER','DISPATCHER')")
@RequiredArgsConstructor
public class ProductController {

    private final ProductService productService;

    @GetMapping
    public ApiResponse<PageResult<ProductResponse>> list(@ModelAttribute ProductQuery query) {
        return ApiResponse.ok(productService.list(query));
    }

    @GetMapping("/{id}")
    public ApiResponse<ProductResponse> detail(@PathVariable Long id) {
        return ApiResponse.ok(productService.detail(id));
    }

    @PostMapping
    public ApiResponse<ProductResponse> create(@RequestBody ProductRequest request) {
        return ApiResponse.ok(productService.create(request));
    }

    @PutMapping("/{id}")
    public ApiResponse<ProductResponse> update(@PathVariable Long id,
                                               @RequestBody ProductRequest request) {
        return ApiResponse.ok(productService.update(id, request));
    }

    @PatchMapping("/{id}/status")
    public ApiResponse<ProductResponse> updateStatus(@PathVariable Long id,
                                                     @Valid @RequestBody StatusRequest request) {
        return ApiResponse.ok(productService.updateStatus(id, request.status()));
    }

    @PostMapping("/{id}/copy")
    public ApiResponse<ProductResponse> copy(@PathVariable Long id) {
        return ApiResponse.ok(productService.copy(id));
    }

    @PostMapping("/batch")
    public ApiResponse<List<ProductResponse>> batch(@RequestBody BatchRequest request,
                                                    @AuthenticationPrincipal LoginUser current) {
        return ApiResponse.ok(productService.batch(request.ids(), request.action(),
                request.value(), current));
    }

    public record StatusRequest(@NotBlank(message = "状态不能为空") String status) {
    }

    /**
     * Bulk action payload: {@code action} is PRICE (value = new price), CATEGORY
     * (value = category id) or STATUS (value = ON_SALE/OFF_SALE).
     */
    public record BatchRequest(List<Long> ids, String action, JsonNode value) {
    }
}
