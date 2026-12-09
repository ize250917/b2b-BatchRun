/**
 * 文件：ProductStockController.java
 * 模块：product（商品/库存管理）
 * 作用：商品维度下的库存端点，挂在 /api/admin/products 下，提供低库存商品列表与手工库存调整接口。
 * 主要内容：
 *   - lowStock：低库存商品列表；
 *   - adjust：手工库存调整。
 * 依赖：StockService、ProductService、StockAdjustRequest、ProductResponse。
 * 被谁使用：前端管理端（商品页 / 库存调整）。
 */
package com.dineflow.product.controller;

import com.dineflow.common.ApiResponse;
import com.dineflow.product.ProductService;
import com.dineflow.product.StockService;
import com.dineflow.product.dto.ProductResponse;
import com.dineflow.product.dto.StockAdjustRequest;
import com.dineflow.security.LoginUser;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * Product-scoped stock endpoints. The literal {@code /low-stock} path is matched ahead of
 * the {@code /{id}} mapping defined by {@link com.dineflow.product.ProductController}.
 */
@RestController
@RequestMapping("/api/admin/products")
@PreAuthorize("hasAnyRole('OWNER','DISPATCHER')")
@RequiredArgsConstructor
public class ProductStockController {

    private final StockService stockService;
    private final ProductService productService;

    /** 查询低库存商品列表（库存 <= 预警阈值），按库存升序。 */
    @GetMapping("/low-stock")
    public ApiResponse<List<ProductResponse>> lowStock() {
        return ApiResponse.ok(productService.lowStock());
    }

    /** 手工调整库存，delta 正数入库、负数出库；这是修改已有商品库存的唯一接口。 */
    @PostMapping("/{id}/stock-adjust")
    public ApiResponse<Integer> adjust(@PathVariable Long id,
                                       @Valid @RequestBody StockAdjustRequest request,
                                       @AuthenticationPrincipal LoginUser current) {
        return ApiResponse.ok(stockService.adjust(id, request.delta(), request.reason(),
                current == null ? null : current.userId(), null));
    }
}
