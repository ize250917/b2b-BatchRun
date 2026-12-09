package com.dineflow.customer;

import com.dineflow.common.ApiResponse;
import com.dineflow.common.PageResult;
import com.dineflow.customer.dto.AddressRequest;
import com.dineflow.customer.dto.AddressResponse;
import com.dineflow.customer.dto.CustomerDetailResponse;
import com.dineflow.customer.dto.CustomerQuery;
import com.dineflow.customer.dto.CustomerRequest;
import com.dineflow.customer.dto.CustomerResponse;
import com.dineflow.customer.dto.PriceBatchRequest;
import com.dineflow.customer.dto.PriceRequest;
import com.dineflow.customer.dto.PriceResponse;
import com.dineflow.security.LoginUser;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/admin/customers")
@PreAuthorize("hasAnyRole('OWNER','DISPATCHER')")
@RequiredArgsConstructor
public class CustomerController {

    private final CustomerService customerService;
    private final CustomerAddressService customerAddressService;
    private final CustomerPriceService customerPriceService;

    // ---------------------------------------------------------------- customers

    //分页查询客户列表
    @GetMapping
    public ApiResponse<PageResult<CustomerResponse>> list(@ModelAttribute CustomerQuery query) {
        return ApiResponse.ok(customerService.list(query));
    }

    //创建客户
    @PostMapping
    public ApiResponse<CustomerResponse> create(@RequestBody CustomerRequest request) {
        return ApiResponse.ok(customerService.create(request));
    }

    //更新客户
    @PutMapping("/{id}")
    public ApiResponse<CustomerResponse> update(@PathVariable Long id,
                                                @RequestBody CustomerRequest request) {
        return ApiResponse.ok(customerService.update(id, request));
    }

    //更新客户状态
    @PatchMapping("/{id}/status")
    public ApiResponse<CustomerResponse> updateStatus(@PathVariable Long id,
                                                      @Valid @RequestBody StatusRequest request) {
        return ApiResponse.ok(customerService.updateStatus(id, request.status()));
    }

    //重置客户密码
    @PostMapping("/{id}/reset-password")
    public ApiResponse<Void> resetPassword(@PathVariable Long id) {
        customerService.resetPassword(id);
        return ApiResponse.ok();
    }

    //查询客户详情
    @GetMapping("/{id}")
    public ApiResponse<CustomerDetailResponse> detail(@PathVariable Long id) {
        return ApiResponse.ok(customerService.detail(id));
    }

    // ---------------------------------------------------------------- addresses

    //查询客户地址列表
    @GetMapping("/{customerId}/addresses")
    public ApiResponse<List<AddressResponse>> listAddresses(@PathVariable Long customerId) {
        return ApiResponse.ok(customerAddressService.list(customerId));
    }

    //创建客户地址
    @PostMapping("/{customerId}/addresses")
    public ApiResponse<AddressResponse> createAddress(@PathVariable Long customerId,
                                                      @RequestBody AddressRequest request) {
        return ApiResponse.ok(customerAddressService.create(customerId, request));
    }

    //更新客户地址
    @PutMapping("/{customerId}/addresses/{addressId}")
    public ApiResponse<AddressResponse> updateAddress(@PathVariable Long customerId,
                                                      @PathVariable Long addressId,
                                                      @RequestBody AddressRequest request) {
        return ApiResponse.ok(customerAddressService.update(customerId, addressId, request));
    }

    //删除客户地址
    @DeleteMapping("/{customerId}/addresses/{addressId}")
    public ApiResponse<Void> deleteAddress(@PathVariable Long customerId,
                                           @PathVariable Long addressId) {
        customerAddressService.delete(customerId, addressId);
        return ApiResponse.ok();
    }

    //设置默认客户地址
    @PatchMapping("/{customerId}/addresses/{addressId}/default")
    public ApiResponse<AddressResponse> setDefaultAddress(@PathVariable Long customerId,
                                                          @PathVariable Long addressId) {
        return ApiResponse.ok(customerAddressService.setDefault(customerId, addressId));
    }

    // ------------------------------------------------------------------- prices

    //查询客户价格列表
    @GetMapping("/{customerId}/prices")
    public ApiResponse<List<PriceResponse>> listPrices(@PathVariable Long customerId) {
        return ApiResponse.ok(customerPriceService.list(customerId));
    }

    //保存客户价格
    @PutMapping("/{customerId}/prices")
    public ApiResponse<PriceResponse> savePrice(@PathVariable Long customerId,
                                                @RequestBody PriceRequest request,
                                                @AuthenticationPrincipal LoginUser current) {
        return ApiResponse.ok(customerPriceService.upsert(customerId, request, current));
    }

    //清除客户价格
    @DeleteMapping("/{customerId}/prices")
    public ApiResponse<Void> clearPrices(@PathVariable Long customerId,
                                         @RequestParam(required = false) Long productId,
                                         @RequestParam(required = false) String reason,
                                         @AuthenticationPrincipal LoginUser current) {
        customerPriceService.clear(customerId, productId, reason, current);
        return ApiResponse.ok();
    }

    //批量保存客户价格
    @PostMapping("/{customerId}/prices/batch")
    public ApiResponse<List<PriceResponse>> batchPrices(@PathVariable Long customerId,
                                                        @RequestBody PriceBatchRequest request,
                                                        @AuthenticationPrincipal LoginUser current) {
        return ApiResponse.ok(customerPriceService.batch(customerId, request, current));
    }

    //客户状态请求
    public record StatusRequest(@NotBlank(message = "状态不能为空") String status) {
    }
}
