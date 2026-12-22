/**
 * 文件：VehicleService.java
 * 模块：dispatch（调度管理）
 * 作用：车辆业务逻辑，负责车辆的查询、新增、更新、启停与删除；校验车牌唯一性、区域与司机有效性，删除前检查配送波次引用。
 * 主要内容：
 *   - list：查询全部车辆（含区域名称、司机姓名）；
 *   - create：新建车辆；
 *   - update：更新车辆；
 *   - updateStatus：启用/停用车辆；
 *   - delete：删除车辆（引用保护）。
 * 依赖：VehicleMapper、RegionMapper、EmployeeMapper、DeliveryWaveMapper、RefGuard、BizException。
 * 被谁使用：VehicleController。
 */
package com.dineflow.dispatch;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.dineflow.common.BizException;
import com.dineflow.common.RefGuard;
import com.dineflow.common.enums.EmployeeRole;
import com.dineflow.common.enums.UserStatus;
import com.dineflow.dispatch.dto.VehicleRequest;
import com.dineflow.dispatch.dto.VehicleResponse;
import com.dineflow.dispatch.entity.DeliveryWave;
import com.dineflow.dispatch.entity.Region;
import com.dineflow.dispatch.entity.Vehicle;
import com.dineflow.dispatch.mapper.DeliveryWaveMapper;
import com.dineflow.dispatch.mapper.RegionMapper;
import com.dineflow.dispatch.mapper.VehicleMapper;
import com.dineflow.system.entity.Employee;
import com.dineflow.system.mapper.EmployeeMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * 车辆业务服务。
 *
 * <p>车辆归属区域、绑定默认司机（必须为 DRIVER 角色）。车牌号保存前会去空格并转大写，全局唯一；
 * 写操作使用事务（{@code @Transactional}），查询为只读事务。删除前通过 {@link RefGuard}
 * 检查配送波次（delivery_wave.vehicle_id）是否引用该车辆，存在引用则拒绝删除。
 */
@Service
@RequiredArgsConstructor
public class VehicleService {

    private final VehicleMapper vehicleMapper;
    private final RegionMapper regionMapper;
    private final EmployeeMapper employeeMapper;
    private final DeliveryWaveMapper deliveryWaveMapper;

    /**
     * 查询全部车辆（按 id 升序），并聚合所属区域名称与默认司机姓名。
     */
    @Transactional(readOnly = true)
    public List<VehicleResponse> list() {
        List<Vehicle> vehicles = vehicleMapper.selectList(new LambdaQueryWrapper<Vehicle>()
                .orderByAsc(Vehicle::getId));
        Map<Long, String> regionNames = regionMapper.selectList(null).stream()
                .collect(Collectors.toMap(Region::getId, Region::getName));
        Map<Long, String> driverNames = employeeMapper.selectList(null).stream()
                .collect(Collectors.toMap(Employee::getId, Employee::getName, (first, second) -> first));
        return vehicles.stream()
                .map(vehicle -> VehicleResponse.from(vehicle,
                        regionNames.get(vehicle.getRegionId()),
                        driverNames.get(vehicle.getDefaultDriverId())))
                .toList();
    }

    /**
     * 新建车辆。车牌必填并归一化（去空格转大写）；载重/容积缺省 0；status 缺省 ENABLED；
     * regionId、defaultDriverId 传了必须存在且司机为 DRIVER 角色；车牌重复抛 409。
     */
    @Transactional
    public VehicleResponse create(VehicleRequest request) {
        String plateNumber = normalizePlate(request.plateNumber());
        ensurePlateAvailable(plateNumber, null);
        validateRegion(request.regionId());
        validateDriver(request.defaultDriverId());

        Vehicle vehicle = new Vehicle();
        vehicle.setPlateNumber(plateNumber);
        vehicle.setLoadCapacityKg(request.loadCapacityKg() == null ? BigDecimal.ZERO : request.loadCapacityKg());
        vehicle.setVolumeCapacityM3(request.volumeCapacityM3() == null ? BigDecimal.ZERO : request.volumeCapacityM3());
        vehicle.setEquivalentCapacity(request.equivalentCapacity() == null
                ? BigDecimal.ZERO : requireNonNegative(request.equivalentCapacity(), "当量上限不能为负数"));
        vehicle.setRegionId(request.regionId());
        vehicle.setDefaultDriverId(request.defaultDriverId());
        vehicle.setStatus(request.status() == null || request.status().isBlank()
                ? UserStatus.ENABLED.name()
                : parseStatus(request.status()).name());
        insertVehicle(vehicle);
        return toResponse(vehicle);
    }

    /**
     * 更新车辆，仅非空字段更新（regionId、defaultDriverId 传 null 表示不修改）；
     * 车牌重复抛 409，车辆不存在抛 404。
     */
    @Transactional
    public VehicleResponse update(Long id, VehicleRequest request) {
        Vehicle vehicle = requireVehicle(id);
        if (request.plateNumber() != null) {
            String plateNumber = normalizePlate(request.plateNumber());
            ensurePlateAvailable(plateNumber, id);
            vehicle.setPlateNumber(plateNumber);
        }
        if (request.loadCapacityKg() != null) {
            vehicle.setLoadCapacityKg(request.loadCapacityKg());
        }
        if (request.volumeCapacityM3() != null) {
            vehicle.setVolumeCapacityM3(request.volumeCapacityM3());
        }
        if (request.equivalentCapacity() != null) {
            vehicle.setEquivalentCapacity(requireNonNegative(request.equivalentCapacity(), "当量上限不能为负数"));
        }
        if (request.regionId() != null) {
            validateRegion(request.regionId());
            vehicle.setRegionId(request.regionId());
        }
        if (request.defaultDriverId() != null) {
            validateDriver(request.defaultDriverId());
            vehicle.setDefaultDriverId(request.defaultDriverId());
        }
        if (request.status() != null && !request.status().isBlank()) {
            vehicle.setStatus(parseStatus(request.status()).name());
        }
        updateVehicle(vehicle);
        return toResponse(vehicle);
    }

    /**
     * 删除车辆。车辆不存在抛 404；被配送波次引用时抛 409。
     */
    @Transactional
    public void delete(Long id) {
        Vehicle vehicle = requireVehicle(id);
        long waveRefs = deliveryWaveMapper.selectCount(new LambdaQueryWrapper<DeliveryWave>()
                .eq(DeliveryWave::getVehicleId, vehicle.getId()));
        RefGuard.ensureUnreferenced("车辆已被配送波次引用，无法删除", waveRefs);
        vehicleMapper.deleteById(vehicle.getId());
    }

    /**
     * 启用/停用车辆。status 为空或不合法抛 400，车辆不存在抛 404。
     */
    @Transactional
    public VehicleResponse updateStatus(Long id, String status) {
        Vehicle vehicle = requireVehicle(id);
        vehicle.setStatus(parseStatus(status).name());
        vehicleMapper.updateById(vehicle);
        return toResponse(vehicle);
    }

    /**
     * 组装响应体，补齐所属区域名称与默认司机姓名。
     */
    private VehicleResponse toResponse(Vehicle vehicle) {
        Region region = vehicle.getRegionId() == null ? null : regionMapper.selectById(vehicle.getRegionId());
        Employee driver = vehicle.getDefaultDriverId() == null ? null
                : employeeMapper.selectById(vehicle.getDefaultDriverId());
        return VehicleResponse.from(vehicle,
                region == null ? null : region.getName(),
                driver == null ? null : driver.getName());
    }

    /**
     * 按 id 查询车辆，不存在抛 404。
     */
    private Vehicle requireVehicle(Long id) {
        Vehicle vehicle = vehicleMapper.selectById(id);
        if (vehicle == null) {
            throw new BizException(HttpStatus.NOT_FOUND, "车辆不存在");
        }
        return vehicle;
    }

    /**
     * The pre-check narrows the race but cannot close it; translate the unique-constraint
     * violation from a concurrent insert/update into the same 409 the API promises.
     */
    private void insertVehicle(Vehicle vehicle) {
        try {
            vehicleMapper.insert(vehicle);
        } catch (DuplicateKeyException ex) {
            throw new BizException(HttpStatus.CONFLICT, "车牌号已存在");
        }
    }

    /**
     * 更新车辆，唯一键冲突（车牌重复）转为 409。
     */
    private void updateVehicle(Vehicle vehicle) {
        try {
            vehicleMapper.updateById(vehicle);
        } catch (DuplicateKeyException ex) {
            throw new BizException(HttpStatus.CONFLICT, "车牌号已存在");
        }
    }

    /**
     * 校验车牌非空，去空格并转大写；为空抛 400。
     */
    private String normalizePlate(String plateNumber) {
        if (plateNumber == null || plateNumber.isBlank()) {
            throw new BizException(HttpStatus.BAD_REQUEST, "车牌号不能为空");
        }
        return plateNumber.trim().toUpperCase(Locale.ROOT);
    }

    /**
     * 校验车牌唯一性（排除指定 id 自身），已存在时抛 409。
     */
    private void ensurePlateAvailable(String plateNumber, Long excludeId) {
        Long count = vehicleMapper.selectCount(new LambdaQueryWrapper<Vehicle>()
                .eq(Vehicle::getPlateNumber, plateNumber)
                .ne(excludeId != null, Vehicle::getId, excludeId));
        if (count != null && count > 0) {
            throw new BizException(HttpStatus.CONFLICT, "车牌号已存在");
        }
    }

    /**
     * 校验区域存在（regionId 非空时），不存在抛 400。
     */
    private void validateRegion(Long regionId) {
        if (regionId != null && regionMapper.selectById(regionId) == null) {
            throw new BizException(HttpStatus.BAD_REQUEST, "区域不存在");
        }
    }

    /**
     * 校验默认司机存在且为 DRIVER 角色，否则抛 400。
     */
    private void validateDriver(Long driverId) {
        if (driverId == null) {
            return;
        }
        Employee driver = employeeMapper.selectById(driverId);
        if (driver == null || !EmployeeRole.DRIVER.name().equals(driver.getRole())) {
            throw new BizException(HttpStatus.BAD_REQUEST, "默认司机必须是司机角色员工");
        }
    }

    /**
     * 校验数值非负（null 或负数抛 400），用于当量上限等非负字段。
     */
    private BigDecimal requireNonNegative(BigDecimal value, String message) {
        if (value == null || value.signum() < 0) {
            throw new BizException(HttpStatus.BAD_REQUEST, message);
        }
        return value;
    }

    /**
     * 解析并归一化状态字符串（去空格、转大写），为空或非法时抛 400。
     */
    private UserStatus parseStatus(String status) {
        if (status == null || status.isBlank()) {
            throw new BizException(HttpStatus.BAD_REQUEST, "状态不能为空");
        }
        try {
            return UserStatus.valueOf(status.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException ex) {
            throw new BizException(HttpStatus.BAD_REQUEST, "状态不合法");
        }
    }
}
