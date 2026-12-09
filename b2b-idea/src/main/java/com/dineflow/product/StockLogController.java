/**
 * 文件：StockLogController.java
 * 模块：product（商品/库存管理）
 * 作用：库存流水的查询接口，提供按商品、类型与时间范围筛选的分页流水列表。
 * 主要内容：
 *   - list：分页查询库存流水。
 * 依赖：StockService、StockLogQuery、StockLogResponse。
 * 被谁使用：前端管理端（库存流水页）。
 */
package com.dineflow.product;

import com.dineflow.common.ApiResponse;
import com.dineflow.common.PageResult;
import com.dineflow.product.dto.StockLogQuery;
import com.dineflow.product.dto.StockLogResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 库存流水控制器。
 * 路由前缀：/api/admin/stock-logs；仅 OWNER、DISPATCHER 角色可访问。
 */
@RestController
@RequestMapping("/api/admin/stock-logs")
@PreAuthorize("hasAnyRole('OWNER','DISPATCHER')")
@RequiredArgsConstructor
public class StockLogController {

    private final StockService stockService;

    /** 分页查询库存流水，按时间倒序。 */
    @GetMapping
    public ApiResponse<PageResult<StockLogResponse>> list(@ModelAttribute StockLogQuery query) {
        return ApiResponse.ok(stockService.query(query));
    }
}
