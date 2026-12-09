package com.dineflow.system;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.dineflow.common.BizException;
import com.dineflow.common.PageResult;
import com.dineflow.common.enums.EmployeeRole;
import com.dineflow.common.enums.UserStatus;
import com.dineflow.security.LoginUser;
import com.dineflow.system.dto.EmployeeQuery;
import com.dineflow.system.dto.EmployeeRequest;
import com.dineflow.system.dto.EmployeeResponse;
import com.dineflow.system.entity.Employee;
import com.dineflow.system.mapper.EmployeeMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Locale;

@Service
@RequiredArgsConstructor
public class EmployeeService {

    static final String DEFAULT_PASSWORD = "123456";

    private final EmployeeMapper employeeMapper;
    private final PasswordEncoder passwordEncoder;

    @Transactional(readOnly = true)
    public PageResult<EmployeeResponse> list(EmployeeQuery query) {
        query.normalize();
        String keyword = trimToNull(query.getKeyword());
        String role = upperOrNull(query.getRole());
        String status = upperOrNull(query.getStatus());

        LambdaQueryWrapper<Employee> wrapper = new LambdaQueryWrapper<Employee>()
                .and(keyword != null, nested -> nested
                        .like(Employee::getName, keyword)
                        .or().like(Employee::getUsername, keyword)
                        .or().like(Employee::getPhone, keyword))
                .eq(role != null, Employee::getRole, role)
                .eq(status != null, Employee::getStatus, status)
                .orderByAsc(Employee::getId);

        Page<Employee> page = employeeMapper.selectPage(
                new Page<>(query.getPage(), query.getSize()), wrapper);
        List<EmployeeResponse> records = page.getRecords().stream()
                .map(EmployeeResponse::from)
                .toList();
        return new PageResult<>(query.getPage(), query.getSize(), page.getTotal(), records);
    }

    @Transactional
    public EmployeeResponse create(EmployeeRequest request) {
        String name = requireText(request.name(), "姓名不能为空");
        String username = requireText(request.username(), "账号不能为空");
        if (request.role() == null || request.role().isBlank()) {
            throw new BizException(HttpStatus.BAD_REQUEST, "角色不能为空");
        }
        String role = parseRole(request.role());
        String status = request.status() == null || request.status().isBlank()
                ? UserStatus.ENABLED.name()
                : parseStatus(request.status()).name();
        ensureUsernameAvailable(username, null);

        Employee employee = new Employee();
        employee.setName(name);
        employee.setUsername(username);
        employee.setPhone(request.phone());
        employee.setRole(role);
        employee.setStatus(status);
        employee.setPassword(passwordEncoder.encode(DEFAULT_PASSWORD));
        employee.setMustChangePassword(true);
        employee.setCreatedAt(LocalDateTime.now());
        employeeMapper.insert(employee);
        return EmployeeResponse.from(employee);
    }

    @Transactional
    public EmployeeResponse update(Long id, EmployeeRequest request, LoginUser current) {
        Employee employee = requireEmployee(id);
        if (request.name() != null) {
            employee.setName(requireText(request.name(), "姓名不能为空"));
        }
        if (request.username() != null) {
            String username = requireText(request.username(), "账号不能为空");
            ensureUsernameAvailable(username, id);
            employee.setUsername(username);
        }
        if (request.phone() != null) {
            employee.setPhone(request.phone());
        }
        if (request.role() != null && !request.role().isBlank()) {
            employee.setRole(parseRole(request.role()));
        }
        if (request.status() != null && !request.status().isBlank()) {
            UserStatus status = parseStatus(request.status());
            ensureNotDisablingSelf(employee, status, current);
            employee.setStatus(status.name());
        }
        employeeMapper.updateById(employee);
        return EmployeeResponse.from(employee);
    }

    @Transactional
    public EmployeeResponse updateStatus(Long id, String status, LoginUser current) {
        Employee employee = requireEmployee(id);
        UserStatus parsed = parseStatus(status);
        ensureNotDisablingSelf(employee, parsed, current);
        employee.setStatus(parsed.name());
        employeeMapper.updateById(employee);
        return EmployeeResponse.from(employee);
    }

    @Transactional
    public void resetPassword(Long id) {
        Employee employee = requireEmployee(id);
        employee.setPassword(passwordEncoder.encode(DEFAULT_PASSWORD));
        employee.setMustChangePassword(true);
        employeeMapper.updateById(employee);
    }

    private Employee requireEmployee(Long id) {
        Employee employee = employeeMapper.selectById(id);
        if (employee == null) {
            throw new BizException(HttpStatus.NOT_FOUND, "员工不存在");
        }
        return employee;
    }

    private void ensureUsernameAvailable(String username, Long excludeId) {
        Long count = employeeMapper.selectCount(new LambdaQueryWrapper<Employee>()
                .eq(Employee::getUsername, username)
                .ne(excludeId != null, Employee::getId, excludeId));
        if (count != null && count > 0) {
            throw new BizException(HttpStatus.CONFLICT, "账号已存在");
        }
    }

    private void ensureNotDisablingSelf(Employee employee, UserStatus status, LoginUser current) {
        if (status == UserStatus.DISABLED && current != null
                && employee.getId().equals(current.userId())) {
            throw new BizException(HttpStatus.CONFLICT, "不能停用当前登录账号");
        }
    }

    private String parseRole(String role) {
        try {
            return EmployeeRole.valueOf(role.trim().toUpperCase(Locale.ROOT)).name();
        } catch (IllegalArgumentException ex) {
            throw new BizException(HttpStatus.BAD_REQUEST, "角色不合法");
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
}
