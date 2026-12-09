package com.dineflow.customer;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.dineflow.common.BizException;
import com.dineflow.common.PageResult;
import com.dineflow.common.enums.PayStatus;
import com.dineflow.common.enums.UserStatus;
import com.dineflow.customer.dto.CustomerDetailResponse;
import com.dineflow.customer.dto.CustomerQuery;
import com.dineflow.customer.dto.CustomerRecentOrder;
import com.dineflow.customer.dto.CustomerRequest;
import com.dineflow.customer.dto.CustomerResponse;
import com.dineflow.customer.entity.Customer;
import com.dineflow.customer.mapper.CustomerMapper;
import com.dineflow.dispatch.entity.Region;
import com.dineflow.dispatch.mapper.RegionMapper;
import com.dineflow.order.entity.Order;
import com.dineflow.order.mapper.OrderMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class CustomerService {

    private static final int RECENT_ORDER_LIMIT = 30;

    private final CustomerMapper customerMapper;
    private final RegionMapper regionMapper;
    private final OrderMapper orderMapper;
    private final CustomerAddressService customerAddressService;
    private final CustomerPriceService customerPriceService;
    private final PasswordEncoder passwordEncoder;

    @Transactional(readOnly = true)
    public PageResult<CustomerResponse> list(CustomerQuery query) {
        query.normalize();
        String keyword = trimToNull(query.getKeyword());
        String status = upperOrNull(query.getStatus());

        LambdaQueryWrapper<Customer> wrapper = new LambdaQueryWrapper<Customer>()
                .and(keyword != null, nested -> nested
                        .like(Customer::getName, keyword)
                        .or().like(Customer::getContactName, keyword)
                        .or().like(Customer::getPhone, keyword))
                .eq(query.getRegionId() != null, Customer::getRegionId, query.getRegionId())
                .eq(status != null, Customer::getStatus, status)
                .eq(query.getHasArrears() != null, Customer::getHasArrears, query.getHasArrears())
                .orderByAsc(Customer::getId);

        Page<Customer> page = customerMapper.selectPage(
                new Page<>(query.getPage(), query.getSize()), wrapper);
        Map<Long, String> regionNames = regionNames();
        Map<Long, BigDecimal> spentByCustomer = paidTotals(
                page.getRecords().stream().map(Customer::getId).toList());
        List<CustomerResponse> records = page.getRecords().stream()
                .map(customer -> CustomerResponse.from(customer,
                        regionNames.get(customer.getRegionId()),
                        spentByCustomer.getOrDefault(customer.getId(), zero())))
                .toList();
        return new PageResult<>(query.getPage(), query.getSize(), page.getTotal(), records);
    }

    @Transactional
    public CustomerResponse create(CustomerRequest request) {
        String name = requireText(request.name(), "客户名称不能为空");
        String phone = requireText(request.phone(), "手机号不能为空");
        validateRegion(request.regionId());
        ensurePhoneAvailable(phone, null);

        Customer customer = new Customer();
        customer.setName(name);
        customer.setContactName(trimToNull(request.contactName()));
        customer.setPhone(phone);
        customer.setPassword(passwordEncoder.encode(lastSixDigits(phone)));
        customer.setRegionId(request.regionId());
        customer.setBusinessOpenTime(trimToNull(request.businessOpenTime()));
        customer.setBusinessCloseTime(trimToNull(request.businessCloseTime()));
        customer.setStatus(request.status() == null || request.status().isBlank()
                ? UserStatus.ENABLED.name()
                : parseStatus(request.status()).name());
        customer.setHasArrears(Boolean.TRUE.equals(request.hasArrears()));
        customer.setRemark(trimToNull(request.remark()));
        customer.setMustChangePassword(true);
        customer.setCreatedAt(LocalDateTime.now());
        insertCustomer(customer);

        if (request.address() != null) {
            customerAddressService.create(customer.getId(), request.address());
        }
        return responseFor(customer);
    }

    @Transactional
    public CustomerResponse update(Long id, CustomerRequest request) {
        Customer customer = requireCustomer(id);
        if (request.name() != null) {
            customer.setName(requireText(request.name(), "客户名称不能为空"));
        }
        if (request.contactName() != null) {
            customer.setContactName(trimToNull(request.contactName()));
        }
        if (request.phone() != null) {
            String phone = requireText(request.phone(), "手机号不能为空");
            ensurePhoneAvailable(phone, id);
            customer.setPhone(phone);
        }
        if (request.regionId() != null) {
            validateRegion(request.regionId());
            customer.setRegionId(request.regionId());
        }
        if (request.businessOpenTime() != null) {
            customer.setBusinessOpenTime(trimToNull(request.businessOpenTime()));
        }
        if (request.businessCloseTime() != null) {
            customer.setBusinessCloseTime(trimToNull(request.businessCloseTime()));
        }
        if (request.status() != null && !request.status().isBlank()) {
            customer.setStatus(parseStatus(request.status()).name());
        }
        if (request.hasArrears() != null) {
            customer.setHasArrears(request.hasArrears());
        }
        if (request.remark() != null) {
            customer.setRemark(trimToNull(request.remark()));
        }
        updateCustomer(customer);

        if (request.address() != null) {
            customerAddressService.syncForCustomer(id, request.address());
        }
        return responseFor(customer);
    }

    @Transactional
    public CustomerResponse updateStatus(Long id, String status) {
        Customer customer = requireCustomer(id);
        customer.setStatus(parseStatus(status).name());
        updateCustomer(customer);
        return responseFor(customer);
    }

    @Transactional
    public void resetPassword(Long id) {
        Customer customer = requireCustomer(id);
        customer.setPassword(passwordEncoder.encode(lastSixDigits(customer.getPhone())));
        customer.setMustChangePassword(true);
        updateCustomer(customer);
    }

    @Transactional(readOnly = true)
    public CustomerDetailResponse detail(Long id) {
        Customer customer = requireCustomer(id);
        // Both aggregates are evaluated by the database: SUM for totalSpent and
        // ORDER BY/LIMIT for the 30 most recent orders.
        BigDecimal totalSpent = totalSpent(id);
        List<CustomerRecentOrder> recentOrders = orderMapper.selectList(
                        new LambdaQueryWrapper<Order>()
                                .eq(Order::getCustomerId, id)
                                .orderByDesc(Order::getCreatedAt)
                                .orderByDesc(Order::getId)
                                .last("LIMIT " + RECENT_ORDER_LIMIT))
                .stream()
                .map(CustomerRecentOrder::from)
                .toList();
        String regionName = lookupRegionName(customer.getRegionId());
        return new CustomerDetailResponse(customer.getId(), customer.getName(),
                customer.getContactName(), customer.getPhone(), customer.getRegionId(), regionName,
                customer.getBusinessOpenTime(), customer.getBusinessCloseTime(), customer.getStatus(),
                customer.getHasArrears(), customer.getRemark(), customer.getMustChangePassword(),
                customer.getCreatedAt(), totalSpent,
                customerAddressService.list(id), customerPriceService.list(id), recentOrders);
    }

    private BigDecimal totalSpent(Long customerId) {
        List<Object> totals = orderMapper.selectObjs(new QueryWrapper<Order>()
                .select("COALESCE(SUM(total_amount), 0)")
                .eq("customer_id", customerId)
                .eq("pay_status", PayStatus.PAID.name()));
        if (totals.isEmpty() || totals.get(0) == null) {
            return zero();
        }
        return new BigDecimal(totals.get(0).toString()).setScale(2, RoundingMode.HALF_UP);
    }

    private CustomerResponse responseFor(Customer customer) {
        BigDecimal totalSpent = paidTotals(List.of(customer.getId()))
                .getOrDefault(customer.getId(), zero());
        return CustomerResponse.from(customer, lookupRegionName(customer.getRegionId()), totalSpent);
    }

    private Map<Long, BigDecimal> paidTotals(List<Long> customerIds) {
        if (customerIds.isEmpty()) {
            return Map.of();
        }
        Map<Long, BigDecimal> totals = new HashMap<>();
        List<Order> orders = orderMapper.selectList(new LambdaQueryWrapper<Order>()
                .in(Order::getCustomerId, customerIds)
                .eq(Order::getPayStatus, PayStatus.PAID.name()));
        for (Order order : orders) {
            totals.merge(order.getCustomerId(), order.getTotalAmount(), BigDecimal::add);
        }
        return totals;
    }

    private Map<Long, String> regionNames() {
        return regionMapper.selectList(null).stream()
                .collect(Collectors.toMap(Region::getId, Region::getName, (first, second) -> first));
    }

    private String lookupRegionName(Long regionId) {
        if (regionId == null) {
            return null;
        }
        Region region = regionMapper.selectById(regionId);
        return region == null ? null : region.getName();
    }

    private Customer requireCustomer(Long id) {
        Customer customer = customerMapper.selectById(id);
        if (customer == null) {
            throw new BizException(HttpStatus.NOT_FOUND, "客户不存在");
        }
        return customer;
    }

    private void insertCustomer(Customer customer) {
        try {
            customerMapper.insert(customer);
        } catch (DuplicateKeyException ex) {
            throw new BizException(HttpStatus.CONFLICT, "手机号已存在");
        }
    }

    private void updateCustomer(Customer customer) {
        try {
            customerMapper.updateById(customer);
        } catch (DuplicateKeyException ex) {
            throw new BizException(HttpStatus.CONFLICT, "手机号已存在");
        }
    }

    private void ensurePhoneAvailable(String phone, Long excludeId) {
        Long count = customerMapper.selectCount(new LambdaQueryWrapper<Customer>()
                .eq(Customer::getPhone, phone)
                .ne(excludeId != null, Customer::getId, excludeId));
        if (count != null && count > 0) {
            throw new BizException(HttpStatus.CONFLICT, "手机号已存在");
        }
    }

    private void validateRegion(Long regionId) {
        if (regionId == null) {
            throw new BizException(HttpStatus.BAD_REQUEST, "区域不能为空");
        }
        if (regionMapper.selectById(regionId) == null) {
            throw new BizException(HttpStatus.BAD_REQUEST, "区域不存在");
        }
    }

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

    private String lastSixDigits(String phone) {
        String value = phone.trim();
        return value.length() <= 6 ? value : value.substring(value.length() - 6);
    }

    private String requireText(String value, String message) {
        if (value == null || value.isBlank()) {
            throw new BizException(HttpStatus.BAD_REQUEST, message);
        }
        return value.trim();
    }

    private String trimToNull(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }

    private String upperOrNull(String value) {
        return value == null || value.isBlank() ? null : value.trim().toUpperCase(Locale.ROOT);
    }

    private BigDecimal zero() {
        return BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
    }
}
