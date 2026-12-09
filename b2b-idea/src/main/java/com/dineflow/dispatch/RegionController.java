/**
 * 文件：RegionController.java
 * 模块：dispatch（调度管理）
 * 作用：配送区域的 REST 接口，提供区域的新增、查询、修改、删除能力，供管理端区域页面调用。
 * 主要内容：
 *   - list：查询全部区域；
 *   - create：新建区域；
 *   - update：更新区域；
 *   - delete：删除区域。
 * 依赖：RegionService。
 * 被谁使用：前端管理端 RegionsView.vue（HTTP 调用）。
 */
package com.dineflow.dispatch;

import com.dineflow.common.ApiResponse;
import com.dineflow.dispatch.dto.RegionRequest;
import com.dineflow.dispatch.dto.RegionResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * 区域管理接口。
 *
 * <p>路由前缀 {@code /api/admin/regions}，仅 OWNER / DISPATCHER 可访问（{@code @PreAuthorize}）。
 * 提供区域的新增、列表查询、修改与删除；删除前会校验是否被客户、地址或车辆引用。
 */
@RestController
@RequestMapping("/api/admin/regions")
@PreAuthorize("hasAnyRole('OWNER','DISPATCHER')")
@RequiredArgsConstructor
public class RegionController {

    private final RegionService regionService;

    /**
     * 查询全部区域，按 sort、id 升序返回。
     */
    @GetMapping
    public ApiResponse<List<RegionResponse>> list() {
        return ApiResponse.ok(regionService.list());
    }

    /**
     * 新建区域。
     */
    @PostMapping
    public ApiResponse<RegionResponse> create(@RequestBody RegionRequest request) {
        return ApiResponse.ok(regionService.create(request));
    }

    /**
     * 按 id 更新区域，非空字段才更新。
     */
    @PutMapping("/{id}")
    public ApiResponse<RegionResponse> update(@PathVariable Long id,
                                              @RequestBody RegionRequest request) {
        return ApiResponse.ok(regionService.update(id, request));
    }

    /**
     * 按 id 删除区域（被客户、地址或车辆引用时返回 409）。
     */
    @DeleteMapping("/{id}")
    public ApiResponse<Void> delete(@PathVariable Long id) {
        regionService.delete(id);
        return ApiResponse.ok();
    }
}
