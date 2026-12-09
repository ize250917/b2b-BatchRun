/**
 * 文件：VehicleController.java
 * 模块：dispatch（调度管理）
 * 作用：配送车辆的 REST 接口，提供车辆的新增、查询、修改、启停与删除能力，供管理端车辆页面调用。
 * 主要内容：
 *   - list：查询全部车辆；
 *   - create：新建车辆；
 *   - update：更新车辆；
 *   - updateStatus：启用/停用车辆；
 *   - delete：删除车辆。
 * 依赖：VehicleService。
 * 被谁使用：前端管理端 VehiclesView.vue（HTTP 调用）。
 */
package com.dineflow.dispatch;

import com.dineflow.common.ApiResponse;
import com.dineflow.dispatch.dto.VehicleRequest;
import com.dineflow.dispatch.dto.VehicleResponse;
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
 * 车辆管理接口。
 *
 * <p>路由前缀 {@code /api/admin/vehicles}，仅 OWNER / DISPATCHER 可访问（{@code @PreAuthorize}）。
 * 提供车辆的列表、新增、修改、启停与删除；删除前会校验是否被配送波次引用。
 */
@RestController
@RequestMapping("/api/admin/vehicles")
@PreAuthorize("hasAnyRole('OWNER','DISPATCHER')")
@RequiredArgsConstructor
public class VehicleController {

    private final VehicleService vehicleService;

    /**
     * 查询全部车辆，按 id 升序返回。
     */
    @GetMapping
    public ApiResponse<List<VehicleResponse>> list() {
        return ApiResponse.ok(vehicleService.list());
    }

    /**
     * 新建车辆。
     */
    @PostMapping
    public ApiResponse<VehicleResponse> create(@RequestBody VehicleRequest request) {
        return ApiResponse.ok(vehicleService.create(request));
    }

    /**
     * 按 id 更新车辆，非空字段才更新。
     */
    @PutMapping("/{id}")
    public ApiResponse<VehicleResponse> update(@PathVariable Long id,
                                               @RequestBody VehicleRequest request) {
        return ApiResponse.ok(vehicleService.update(id, request));
    }

    /**
     * 按 id 启用/停用车辆。
     */
    @PatchMapping("/{id}/status")
    public ApiResponse<VehicleResponse> updateStatus(@PathVariable Long id,
                                                     @Valid @RequestBody StatusRequest request) {
        return ApiResponse.ok(vehicleService.updateStatus(id, request.status()));
    }

    /**
     * 按 id 删除车辆（被配送波次引用时返回 409）。
     */
    @DeleteMapping("/{id}")
    public ApiResponse<Void> delete(@PathVariable Long id) {
        vehicleService.delete(id);
        return ApiResponse.ok();
    }

    /**
     * 启用/停用请求体：status 必填（ENABLED/DISABLED）。
     */
    public record StatusRequest(@NotBlank(message = "状态不能为空") String status) {
    }
}
