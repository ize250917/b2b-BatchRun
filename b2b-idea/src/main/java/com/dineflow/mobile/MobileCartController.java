package com.dineflow.mobile;

import com.dineflow.common.ApiResponse;
import com.dineflow.mobile.dto.MobileCartAddRequest;
import com.dineflow.mobile.dto.MobileCartItemResponse;
import com.dineflow.mobile.dto.MobileCartUpdateRequest;
import com.dineflow.security.CurrentUser;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * 小程序购物车接口。
 */
@RestController
@RequestMapping("/api/mobile/cart")
@PreAuthorize("hasRole('CUSTOMER')")
@RequiredArgsConstructor
public class MobileCartController {

    private final MobileCartService cartService;

    @GetMapping
    public ApiResponse<List<MobileCartItemResponse>> list() {
        return ApiResponse.ok(cartService.list(CurrentUser.id()));
    }

    @PostMapping("/items")
    public ApiResponse<MobileCartItemResponse> add(@RequestBody MobileCartAddRequest request) {
        return ApiResponse.ok(cartService.add(CurrentUser.id(), request));
    }

    @PutMapping("/items/{id}")
    public ApiResponse<MobileCartItemResponse> update(@PathVariable Long id,
                                                      @RequestBody MobileCartUpdateRequest request) {
        return ApiResponse.ok(cartService.update(CurrentUser.id(), id, request));
    }

    @DeleteMapping("/items/{id}")
    public ApiResponse<Void> delete(@PathVariable Long id) {
        cartService.delete(CurrentUser.id(), id);
        return ApiResponse.ok();
    }

    @DeleteMapping
    public ApiResponse<Void> clear(
            @RequestParam(defaultValue = "false") boolean checkedOnly) {
        cartService.clear(CurrentUser.id(), checkedOnly);
        return ApiResponse.ok();
    }
}
