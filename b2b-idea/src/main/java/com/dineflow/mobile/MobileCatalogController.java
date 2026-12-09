package com.dineflow.mobile;

import com.dineflow.common.ApiResponse;
import com.dineflow.common.PageResult;
import com.dineflow.mobile.dto.MobileProductQuery;
import com.dineflow.mobile.dto.MobileProductResponse;
import com.dineflow.product.dto.CategoryResponse;
import com.dineflow.security.CurrentUser;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * 小程序商品浏览接口。
 */
@RestController
@RequestMapping("/api/mobile")
@PreAuthorize("hasRole('CUSTOMER')")
@RequiredArgsConstructor
public class MobileCatalogController {

    private final MobileCatalogService catalogService;

    @GetMapping("/categories")
    public ApiResponse<List<CategoryResponse>> categories() {
        return ApiResponse.ok(catalogService.categories());
    }

    @GetMapping("/products")
    public ApiResponse<PageResult<MobileProductResponse>> products(
            @ModelAttribute MobileProductQuery query) {
        return ApiResponse.ok(catalogService.products(query, CurrentUser.id()));
    }

    @GetMapping("/products/{id}")
    public ApiResponse<MobileProductResponse> product(@PathVariable Long id) {
        return ApiResponse.ok(catalogService.detail(id, CurrentUser.id()));
    }
}
