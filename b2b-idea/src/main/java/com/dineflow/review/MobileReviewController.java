/**
 * 文件：MobileReviewController.java
 * 模块：review（评价模块）
 * 作用：小程序评价接口，商户对已完成订单提交评分、文字评价和标签。
 * 主要内容：
 *   - POST /api/mobile/orders/{id}/review：提交评价，仅 CUSTOMER 可访问。
 * 依赖：ReviewService、CurrentUser。
 * 被谁使用：微信小程序评价页。
 */
package com.dineflow.review;

import com.dineflow.common.ApiResponse;
import com.dineflow.review.ReviewService.ReviewRequest;
import com.dineflow.review.ReviewService.ReviewResponse;
import com.dineflow.security.CurrentUser;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 小程序评价接口。
 */
@RestController
@RequestMapping("/api/mobile/orders")
@PreAuthorize("hasRole('CUSTOMER')")
@RequiredArgsConstructor
public class MobileReviewController {

    private final ReviewService reviewService;

    /**
     * 对已完成订单提交评价。
     *
     * @param id      订单 ID
     * @param request 评分（1–5）、评价内容（可空）、标签（可空）
     * @return 新创建的评价
     */
    @PostMapping("/{id}/review")
    public ApiResponse<ReviewResponse> review(@PathVariable Long id,
                                              @RequestBody ReviewRequest request) {
        return ApiResponse.ok(reviewService.create(id, request, CurrentUser.id()));
    }
}
