/**
 * 文件：AdminReviewController.java
 * 模块：review（评价模块）
 * 作用：管理端评价查询接口：分页列表与按车辆评分汇总，仅 OWNER / DISPATCHER 可访问。
 * 主要内容：
 *   - GET /api/admin/reviews：分页列表，支持车辆、评分、评价日期范围筛选；
 *   - GET /api/admin/reviews/summary：按车辆（可不传，统计全部）返回平均分、评价数、星级分布。
 * 依赖：ReviewService。
 * 被谁使用：管理端评价页面（b2b-web）。
 */
package com.dineflow.review;

import com.dineflow.common.ApiResponse;
import com.dineflow.common.PageResult;
import com.dineflow.review.ReviewService.ReviewQuery;
import com.dineflow.review.ReviewService.ReviewResponse;
import com.dineflow.review.ReviewService.ReviewSummaryResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * 管理端评价接口。
 */
@RestController
@RequestMapping("/api/admin/reviews")
@PreAuthorize("hasAnyRole('OWNER','DISPATCHER')") //权限控制：仅 OWNER / DISPATCHER 可访问
@RequiredArgsConstructor
public class AdminReviewController {

    private final ReviewService reviewService;

    /**
     * 评价分页列表：vehicleId、rating、startDate、endDate、page、size。
     */
    @GetMapping
    public ApiResponse<PageResult<ReviewResponse>> list(@ModelAttribute ReviewQuery query) {
        return ApiResponse.ok(reviewService.list(query));
    }

    /**
     * 评价汇总：vehicleId 可不传，不传时统计全部评价。
     */
    @GetMapping("/summary")
    public ApiResponse<ReviewSummaryResponse> summary(
            @RequestParam(required = false) Long vehicleId) {
        return ApiResponse.ok(reviewService.summary(vehicleId));
    }
}
