package com.dineflow.order;

import com.dineflow.common.ApiResponse;
import com.dineflow.common.PageResult;
import com.dineflow.order.dto.TaskAssignRequest;
import com.dineflow.order.dto.TaskDetailResponse;
import com.dineflow.order.dto.TaskQuery;
import com.dineflow.order.dto.TaskResponse;
import com.dineflow.order.dto.TaskStatusRequest;
import com.dineflow.security.CurrentUser;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 管理端订单接口（当前只实现查询）。
 */
@RestController
@RequestMapping("/api/admin/tasks")
@PreAuthorize("hasAnyRole('OWNER','DISPATCHER')")
@RequiredArgsConstructor
public class AdminTaskController {

    private final OrderQueryService orderQueryService;
    private final AdminTaskService adminTaskService;

    /**
     * 订单列表：orderNo（订单号，模糊）、status（订单状态）、customerName（商户名称，模糊）、
     * startDate（下单开始日期）、endDate（下单结束日期）、page（页码）、size（每页条数）。
     */
    @GetMapping
    public ApiResponse<PageResult<TaskResponse>> list(@ModelAttribute TaskQuery query) {
        return ApiResponse.ok(orderQueryService.list(query));
    }

    /**
     * 订单详情：基础信息 + 明细 + 状态时间轴 + 批次/车辆。
     */
    @GetMapping("/{id}")
    public ApiResponse<TaskDetailResponse> detail(@PathVariable Long id) {
        return ApiResponse.ok(orderQueryService.detail(id));
    }

    /**
     * 状态流转：toStatus（目标状态）、reason（原因）。
     */
    @PatchMapping("/{id}/status")
    public ApiResponse<TaskDetailResponse> updateStatus(
            @PathVariable Long id,
            @RequestBody TaskStatusRequest request) {
        return ApiResponse.ok(adminTaskService.updateStatus(id, request, CurrentUser.id()));
    }

    /**
     * 手工分车：vehicleId（车辆 ID，必填）、driverId（司机 ID，可不传）。
     */
    @PostMapping("/{id}/assign")
    public ApiResponse<TaskDetailResponse> assign(
            @PathVariable Long id,
            @RequestBody TaskAssignRequest request) {
        return ApiResponse.ok(adminTaskService.assign(id, request, CurrentUser.id()));
    }
}
