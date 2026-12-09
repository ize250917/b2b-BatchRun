package com.dineflow.customer;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.dineflow.common.BizException;
import com.dineflow.common.RefGuard;
import com.dineflow.common.enums.OrderStatus;
import com.dineflow.customer.dto.AddressRequest;
import com.dineflow.customer.dto.AddressResponse;
import com.dineflow.customer.entity.CustomerAddress;
import com.dineflow.customer.mapper.CustomerAddressMapper;
import com.dineflow.customer.mapper.CustomerMapper;
import com.dineflow.dispatch.entity.Region;
import com.dineflow.dispatch.mapper.RegionMapper;
import com.dineflow.order.entity.Order;
import com.dineflow.order.mapper.OrderMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class CustomerAddressService {

    private final CustomerAddressMapper addressMapper;
    private final CustomerMapper customerMapper;
    private final RegionMapper regionMapper;
    private final OrderMapper orderMapper;

    //查询该客户的地址列表
    @Transactional(readOnly = true)
    public List<AddressResponse> list(Long customerId) {
        //
        requireCustomer(customerId);
        //查询该客户的所有地址
        List<CustomerAddress> addresses = addressMapper.selectList(
                new LambdaQueryWrapper<CustomerAddress>()
                        .eq(CustomerAddress::getCustomerId, customerId)
                        .orderByDesc(CustomerAddress::getIsDefault)
                        .orderByAsc(CustomerAddress::getId));
        //获取区域名称映射表
        Map<Long, String> regionNames = regionNames();
        return addresses.stream()
                .map(address -> AddressResponse.from(address, regionNames.get(address.getRegionId())))
                .toList();
    }

    //新增客户地址
    @Transactional
    public AddressResponse create(Long customerId, AddressRequest request) {
        requireCustomer(customerId);
        validate(request);
        //判断客户是否为第一个地址
        boolean firstAddress = addressMapper.selectCount(new LambdaQueryWrapper<CustomerAddress>()
                .eq(CustomerAddress::getCustomerId, customerId)) == 0;
        //首个地址自动设为默认地址
        boolean makeDefault = firstAddress || Boolean.TRUE.equals(request.isDefault());
        if (makeDefault) {
            clearDefaults(customerId, null);
        }

        CustomerAddress address = new CustomerAddress();
        apply(address, request);
        address.setCustomerId(customerId);
        address.setIsDefault(makeDefault);
        address.setCreatedAt(LocalDateTime.now());
        addressMapper.insert(address);
        return toResponse(address);
    }

    //更新客户地址
    @Transactional
    public AddressResponse update(Long customerId, Long addressId, AddressRequest request) {
        requireCustomer(customerId);
        CustomerAddress address = requireAddress(customerId, addressId);
        validate(request);
        apply(address, request);
        if (Boolean.TRUE.equals(request.isDefault())) {
            clearDefaults(customerId, addressId);
            address.setIsDefault(true);
        } else if (Boolean.FALSE.equals(request.isDefault())) {
            address.setIsDefault(false);
        }
        addressMapper.updateById(address);
        return toResponse(address);
    }

    //删除客户地址
    @Transactional
    public void delete(Long customerId, Long addressId) {
        requireCustomer(customerId);
        CustomerAddress address = requireAddress(customerId, addressId);
        long openOrderRefs = orderMapper.selectCount(new LambdaQueryWrapper<Order>()
                .eq(Order::getAddressId, address.getId())
                .notIn(Order::getStatus, OrderStatus.COMPLETED.name(), OrderStatus.CANCELED.name()));
        RefGuard.ensureUnreferenced("地址被未完结订单引用，无法删除", openOrderRefs);
        addressMapper.deleteById(address.getId());
    }

    //设置指定地址为默认地址
    @Transactional
    public AddressResponse setDefault(Long customerId, Long addressId) {
        requireCustomer(customerId);
        CustomerAddress address = requireAddress(customerId, addressId);
        clearDefaults(customerId, addressId);
        address.setIsDefault(true);
        addressMapper.updateById(address);
        return toResponse(address);
    }


    /**
     * 根据客户信息同步地址
     * <p>
     * 规则：
     * <ul>
     *     <li>若请求中携带地址 ID，则更新该地址</li>
     *     <li>否则更新客户当前默认地址</li>
     *     <li>若客户尚无地址，则新建地址</li>
     * </ul>
     * </p>
     */
    @Transactional
    public AddressResponse syncForCustomer(Long customerId, AddressRequest request) {
        if (request.id() != null) {
            return update(customerId, request.id(), request);
        }
        CustomerAddress existing = addressMapper.selectOne(new LambdaQueryWrapper<CustomerAddress>()
                .eq(CustomerAddress::getCustomerId, customerId)
                .orderByDesc(CustomerAddress::getIsDefault)
                .orderByAsc(CustomerAddress::getId)
                .last("LIMIT 1"));
        if (existing != null) {
            return update(customerId, existing.getId(), request);
        }
        return create(customerId, request);
    }

    //校验地址请求参数
    private void validate(AddressRequest request) {
        if (request == null) {
            throw new BizException(HttpStatus.BAD_REQUEST, "地址不能为空");
        }
        requireText(request.detailAddress(), "详细地址不能为空");
        if (request.regionId() == null) {
            throw new BizException(HttpStatus.BAD_REQUEST, "区域不能为空");
        }
        if (regionMapper.selectById(request.regionId()) == null) {
            throw new BizException(HttpStatus.BAD_REQUEST, "区域不存在");
        }
        if (request.longitude() == null) {
            throw new BizException(HttpStatus.BAD_REQUEST, "经度不能为空");
        }
        if (request.latitude() == null) {
            throw new BizException(HttpStatus.BAD_REQUEST, "纬度不能为空");
        }
    }

    //将请求参数应用到地址实体
    private void apply(CustomerAddress address, AddressRequest request) {
        address.setName(trimToNull(request.name()));
        address.setDetailAddress(request.detailAddress().trim());
        address.setContactName(trimToNull(request.contactName()));
        address.setPhone(trimToNull(request.phone()));
        address.setRegionId(request.regionId());
        address.setLongitude(request.longitude());
        address.setLatitude(request.latitude());
    }

    //清除客户其他默认地址
    private void clearDefaults(Long customerId, Long excludeId) {
        List<CustomerAddress> defaults = addressMapper.selectList(
                new LambdaQueryWrapper<CustomerAddress>()
                        .eq(CustomerAddress::getCustomerId, customerId)
                        .eq(CustomerAddress::getIsDefault, true)
                        .ne(excludeId != null, CustomerAddress::getId, excludeId));
        for (CustomerAddress address : defaults) {
            address.setIsDefault(false);
            addressMapper.updateById(address);
        }
    }

    //校验并获取客户地址
    private CustomerAddress requireAddress(Long customerId, Long addressId) {
        CustomerAddress address = addressMapper.selectById(addressId);
        if (address == null || !customerId.equals(address.getCustomerId())) {
            throw new BizException(HttpStatus.NOT_FOUND, "地址不存在");
        }
        return address;
    }

    //校验客户是否存在
    private void requireCustomer(Long customerId) {
        if (customerId == null || customerMapper.selectById(customerId) == null) {
            throw new BizException(HttpStatus.NOT_FOUND, "客户不存在");
        }
    }

    //转换为地址响应对象
    private AddressResponse toResponse(CustomerAddress address) {
        Region region = regionMapper.selectById(address.getRegionId());
        return AddressResponse.from(address, region == null ? null : region.getName());
    }

    //获取所有区域名称映射（区域 ID -> 区域名称）
    private Map<Long, String> regionNames() {
        return regionMapper.selectList(null).stream()
                .collect(Collectors.toMap(Region::getId, Region::getName, (first, second) -> first));
    }

    //校验文本非空并返回 trim 后的值
    private String requireText(String value, String message) {
        if (value == null || value.isBlank()) {
            throw new BizException(HttpStatus.BAD_REQUEST, message);
        }
        return value.trim();
    }

    //若字符串为空则返回 null，否则返回 trim 后的值
    private String trimToNull(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }
}
