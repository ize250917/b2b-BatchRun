package com.dineflow.order;

import com.dineflow.common.ApiResponse;
import com.dineflow.common.PageResult;
import com.dineflow.order.dto.MobileOrderCreateRequest;
import com.dineflow.order.dto.MobileOrderDetailResponse;
import com.dineflow.order.dto.MobileOrderQuery;
import com.dineflow.order.dto.MobileReassignRequest;
import com.dineflow.order.dto.TaskDetailResponse;
import com.dineflow.order.dto.TaskResponse;
import com.dineflow.payment.MobilePaymentService;
import com.dineflow.payment.dto.PayResponse;
import com.dineflow.security.CurrentUser;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * 小程序订单接口。
 */
@RestController
@RequestMapping("/api/mobile/orders")
@PreAuthorize("hasRole('CUSTOMER')")
@RequiredArgsConstructor
public class MobileOrderController {

    //小程序订单
    private final MobileOrderService mobileOrderService;
    //小程序订单查询
    private final MobileOrderQueryService mobileOrderQueryService;
    //小程序付款
    private final MobilePaymentService mobilePaymentService;

    //创建订单
    @PostMapping
    public ApiResponse<MobileOrderDetailResponse> create(
            @RequestBody MobileOrderCreateRequest request) {
        return ApiResponse.ok(mobileOrderService.create(request, CurrentUser.id()));
    }

    //我的订单列表
    @GetMapping
    public ApiResponse<PageResult<TaskResponse>> list(@ModelAttribute MobileOrderQuery query) {
        return ApiResponse.ok(mobileOrderQueryService.list(CurrentUser.id(), query));
    }

    //订单详情
    @GetMapping("/{id}")
    public ApiResponse<TaskDetailResponse> detail(@PathVariable Long id) {
        return ApiResponse.ok(mobileOrderQueryService.detail(id, CurrentUser.id()));
    }

    //按订单号查询（智能客服工具）
    @GetMapping("/by-no/{orderNo}")
    public ApiResponse<TaskDetailResponse> detailByNo(@PathVariable String orderNo) {
        return ApiResponse.ok(mobileOrderQueryService.detailByNo(orderNo, CurrentUser.id()));
    }

    //异常改派（智能客服工具）
    @PostMapping("/by-no/{orderNo}/reassign")
    public ApiResponse<TaskDetailResponse> reassign(@PathVariable String orderNo,
                                                    @RequestBody MobileReassignRequest request) {
        mobileOrderService.reassign(orderNo, CurrentUser.id(), request.reason());
        return ApiResponse.ok(mobileOrderQueryService.detailByNo(orderNo, CurrentUser.id()));
    }

    //删除订单（按取消处理，不物理删除）
    @DeleteMapping("/{id}")
    public ApiResponse<Void> delete(@PathVariable Long id,
                                    @RequestParam(required = false) String reason) {
        mobileOrderService.cancel(id, CurrentUser.id(), reason);
        return ApiResponse.ok();
    }

    //支付订单
    @PostMapping("/{id}/pay")
    public ApiResponse<PayResponse> pay(@PathVariable Long id) {
        return ApiResponse.ok(mobilePaymentService.pay(id, CurrentUser.id()));
    }
}
