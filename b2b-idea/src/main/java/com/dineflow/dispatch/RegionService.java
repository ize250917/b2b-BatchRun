/**
 * 文件：RegionService.java
 * 模块：dispatch（调度管理）
 * 作用：区域业务逻辑，负责区域的查询、新增、更新与删除；删除前校验客户、客户地址、车辆三类引用。
 * 主要内容：
 *   - list：查询全部区域；
 *   - create：新建区域；
 *   - update：更新区域；
 *   - delete：删除区域（引用保护）。
 * 依赖：RegionMapper、CustomerMapper、CustomerAddressMapper、VehicleMapper、RefGuard、BizException。
 * 被谁使用：RegionController。
 */
package com.dineflow.dispatch;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.dineflow.common.BizException;
import com.dineflow.common.RefGuard;
import com.dineflow.common.enums.UserStatus;
import com.dineflow.customer.entity.Customer;
import com.dineflow.customer.entity.CustomerAddress;
import com.dineflow.customer.mapper.CustomerAddressMapper;
import com.dineflow.customer.mapper.CustomerMapper;
import com.dineflow.dispatch.dto.RegionRequest;
import com.dineflow.dispatch.dto.RegionResponse;
import com.dineflow.dispatch.entity.Region;
import com.dineflow.dispatch.entity.Vehicle;
import com.dineflow.dispatch.mapper.RegionMapper;
import com.dineflow.dispatch.mapper.VehicleMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Locale;

/**
 * 区域业务服务。
 *
 * <p>区域是客户、客户地址、车辆及后续波次的归属基础资料。写操作使用事务（{@code @Transactional}），
 * 查询为只读事务。删除前通过 {@link RefGuard} 检查客户（customer.region_id）、客户地址
 * （customer_address.region_id）、车辆（vehicle.region_id）是否仍引用该区域，存在引用则拒绝删除。
 */
@Service
@RequiredArgsConstructor
public class RegionService {

    private final RegionMapper regionMapper;
    private final CustomerMapper customerMapper;
    private final CustomerAddressMapper customerAddressMapper;
    private final VehicleMapper vehicleMapper;

    /**
     * 查询全部区域，按 sort、id 升序，并转为响应体返回。
     */
    @Transactional(readOnly = true)
    public List<RegionResponse> list() {
        List<Region> regions = regionMapper.selectList(new LambdaQueryWrapper<Region>()
                .orderByAsc(Region::getSort)
                .orderByAsc(Region::getId));
        return regions.stream().map(RegionResponse::from).toList();
    }

    /**
     * 新建区域。名称必填；sort 缺省 0；status 缺省 ENABLED。名称空白或状态非法时抛 400。
     */
    @Transactional
    public RegionResponse create(RegionRequest request) {
        Region region = new Region();
        region.setName(requireText(request.name(), "区域名称不能为空"));
        region.setDepotLng(request.depotLng());
        region.setDepotLat(request.depotLat());
        region.setSort(request.sort() == null ? 0 : request.sort());
        region.setStatus(request.status() == null || request.status().isBlank()
                ? UserStatus.ENABLED.name()
                : parseStatus(request.status()).name());
        regionMapper.insert(region);
        return RegionResponse.from(region);
    }

    /**
     * 更新区域，仅非空字段更新（经纬度传 null 表示不修改）；区域不存在抛 404。
     */
    @Transactional
    public RegionResponse update(Long id, RegionRequest request) {
        Region region = requireRegion(id);
        if (request.name() != null) {
            region.setName(requireText(request.name(), "区域名称不能为空"));
        }
        if (request.depotLng() != null) {
            region.setDepotLng(request.depotLng());
        }
        if (request.depotLat() != null) {
            region.setDepotLat(request.depotLat());
        }
        if (request.sort() != null) {
            region.setSort(request.sort());
        }
        if (request.status() != null && !request.status().isBlank()) {
            region.setStatus(parseStatus(request.status()).name());
        }
        regionMapper.updateById(region);
        return RegionResponse.from(region);
    }

    /**
     * 删除区域。区域不存在抛 404；被客户、客户地址或车辆引用时抛 409。
     */
    @Transactional
    public void delete(Long id) {
        Region region = requireRegion(id);
        long customerRefs = customerMapper.selectCount(new LambdaQueryWrapper<Customer>()
                .eq(Customer::getRegionId, region.getId()));
        long addressRefs = customerAddressMapper.selectCount(new LambdaQueryWrapper<CustomerAddress>()
                .eq(CustomerAddress::getRegionId, region.getId()));
        long vehicleRefs = vehicleMapper.selectCount(new LambdaQueryWrapper<Vehicle>()
                .eq(Vehicle::getRegionId, region.getId()));
        RefGuard.ensureUnreferenced("区域已被客户、地址或车辆引用，无法删除",
                customerRefs, addressRefs, vehicleRefs);
        regionMapper.deleteById(region.getId());
    }

    /**
     * 按 id 查询区域，不存在抛 404。
     */
    private Region requireRegion(Long id) {
        Region region = regionMapper.selectById(id);
        if (region == null) {
            throw new BizException(HttpStatus.NOT_FOUND, "区域不存在");
        }
        return region;
    }

    /**
     * 解析并归一化状态字符串（去空格、转大写），非法时抛 400。
     */
    private UserStatus parseStatus(String status) {
        try {
            return UserStatus.valueOf(status.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException ex) {
            throw new BizException(HttpStatus.BAD_REQUEST, "状态不合法");
        }
    }

    /**
     * 校验非空文本并去空格返回；为空白时抛 400（使用给定消息）。
     */
    private String requireText(String value, String message) {
        if (value == null || value.isBlank()) {
            throw new BizException(HttpStatus.BAD_REQUEST, message);
        }
        return value.trim();
    }
}
