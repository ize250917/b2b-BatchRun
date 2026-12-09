package com.dineflow.mobile;

import com.dineflow.common.ApiResponse;
import com.dineflow.customer.CustomerAddressService;
import com.dineflow.customer.dto.AddressRequest;
import com.dineflow.customer.dto.AddressResponse;
import com.dineflow.security.CurrentUser;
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
 * 小程序收货地址接口。customerId 一律从 JWT 取，不允许路径参数传。
 */
@RestController
@RequestMapping("/api/mobile/addresses")
@PreAuthorize("hasRole('CUSTOMER')")
@RequiredArgsConstructor
public class MobileAddressController {

    private final CustomerAddressService addressService;

    //获取地址列表
    @GetMapping
    public ApiResponse<List<AddressResponse>> list() {
        return ApiResponse.ok(addressService.list(CurrentUser.id()));
    }

    //创建地址
    @PostMapping
    public ApiResponse<AddressResponse> create(@RequestBody AddressRequest request) {
        return ApiResponse.ok(addressService.create(CurrentUser.id(), request));
    }

    //更新地址
    @PutMapping("/{id}")
    public ApiResponse<AddressResponse> update(@PathVariable Long id,
                                               @RequestBody AddressRequest request) {
        return ApiResponse.ok(addressService.update(CurrentUser.id(), id, request));
    }

    //删除地址
    @DeleteMapping("/{id}")
    public ApiResponse<Void> delete(@PathVariable Long id) {
        addressService.delete(CurrentUser.id(), id);
        return ApiResponse.ok();
    }

    //设置默认地址
    @PatchMapping("/{id}/default")
    public ApiResponse<AddressResponse> setDefault(@PathVariable Long id) {
        return ApiResponse.ok(addressService.setDefault(CurrentUser.id(), id));
    }
}
