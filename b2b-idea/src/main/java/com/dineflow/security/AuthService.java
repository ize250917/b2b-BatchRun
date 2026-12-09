/**
 * 文件：AuthService.java
 * 模块：security（认证与鉴权）
 * 作用：认证核心业务，负责员工/客户两种账号的登录、当前用户信息查询与修改密码。
 * 主要内容：
 *   - login：登录并签发 JWT；
 *   - me：查询当前登录用户；
 *   - changePassword：校验旧密码后更新密码；
 *   - requireEnabled / requirePassword / requireOldPassword：私有校验辅助方法。
 * 依赖：EmployeeMapper、CustomerMapper、PasswordEncoder（BCrypt）、JwtService、BizException。
 * 被谁使用：AuthController。
 */
package com.dineflow.security;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.dineflow.common.BizException;
import com.dineflow.common.enums.UserStatus;
import com.dineflow.customer.entity.Customer;
import com.dineflow.customer.mapper.CustomerMapper;
import com.dineflow.security.dto.ChangePasswordRequest;
import com.dineflow.security.dto.LoginRequest;
import com.dineflow.security.dto.LoginResponse;
import com.dineflow.system.entity.Employee;
import com.dineflow.system.mapper.EmployeeMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 认证服务。统一处理员工（ADMIN）与客户（CUSTOMER）两种账号的登录与改密。
 * 登录失败不区分账号不存在与密码错误，统一返回“用户名或密码错误”，避免撞库探测；
 * 账号停用返回 403；密码经 BCrypt 校验。
 */
@Service
@RequiredArgsConstructor
public class AuthService {

    private static final String TYPE_ADMIN = "ADMIN";
    private static final String TYPE_CUSTOMER = "CUSTOMER";
    private static final String ROLE_CUSTOMER = "CUSTOMER";

    private final EmployeeMapper employeeMapper;
    private final CustomerMapper customerMapper;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;

    /**
     * 登录。
     * 根据请求中的 type 区分员工（ADMIN）与客户（CUSTOMER）账号：
     * 员工按 username 查 employee，客户按手机号查 customer。
     * 依次校验账号是否存在（401）、状态是否启用（403）、密码是否匹配（401），
     * 通过后签发 JWT 并返回用户信息。
     *
     * @param request 登录请求（用户名、密码、登录类型）
     * @return 登录响应（token、用户 id、角色、显示名、是否需要改密）
     */
    @Transactional(readOnly = true)
    public LoginResponse login(LoginRequest request) {
        if (TYPE_CUSTOMER.equals(request.type())) {
            Customer customer = customerMapper.selectOne(new LambdaQueryWrapper<Customer>()
                    .eq(Customer::getPhone, request.username()));
            if (customer == null) {
                throw new BizException(HttpStatus.UNAUTHORIZED, "用户名或密码错误");
            }
            requireEnabled(customer.getStatus());
            requirePassword(request.password(), customer.getPassword());
            LoginUser user = new LoginUser(customer.getId(), ROLE_CUSTOMER, customer.getName());
            return new LoginResponse(jwtService.issue(user), customer.getId(), ROLE_CUSTOMER,
                    customer.getName(), customer.getMustChangePassword());
        }
        if (TYPE_ADMIN.equals(request.type())) {
            Employee employee = employeeMapper.selectOne(new LambdaQueryWrapper<Employee>()
                    .eq(Employee::getUsername, request.username()));
            if (employee == null) {
                throw new BizException(HttpStatus.UNAUTHORIZED, "用户名或密码错误");
            }
            requireEnabled(employee.getStatus());
            requirePassword(request.password(), employee.getPassword());
            LoginUser user = new LoginUser(employee.getId(), employee.getRole(), employee.getName());
            return new LoginResponse(jwtService.issue(user), employee.getId(), employee.getRole(),
                    employee.getName(), employee.getMustChangePassword());
        }
        throw new BizException(HttpStatus.BAD_REQUEST, "登录类型必须为 ADMIN 或 CUSTOMER");
    }

    /**
     * 查询当前登录用户信息。
     * 按角色区分客户与员工，重新从数据库读取最新信息；账号已删除时抛 401。
     *
     * @param current 当前登录用户（由 JWT 解析得到）
     * @return 用户信息（token 恒为 null）
     */
    @Transactional(readOnly = true)
    public LoginResponse me(LoginUser current) {
        if (ROLE_CUSTOMER.equals(current.role())) {
            Customer customer = customerMapper.selectById(current.userId());
            if (customer == null) {
                throw new BizException(HttpStatus.UNAUTHORIZED, "账号不存在");
            }
            return new LoginResponse(null, customer.getId(), ROLE_CUSTOMER,
                    customer.getName(), customer.getMustChangePassword());
        }
        Employee employee = employeeMapper.selectById(current.userId());
        if (employee == null) {
            throw new BizException(HttpStatus.UNAUTHORIZED, "账号不存在");
        }
        return new LoginResponse(null, employee.getId(), employee.getRole(),
                employee.getName(), employee.getMustChangePassword());
    }

    /**
     * 修改当前登录用户密码。
     * 先校验旧密码（错误抛 400“原密码错误”），再对新密码做 BCrypt 加密并更新，
     * 同时将 mustChangePassword 置为 false。
     *
     * @param current 当前登录用户
     * @param request 改密请求（旧密码、新密码）
     */
    @Transactional
    public void changePassword(LoginUser current, ChangePasswordRequest request) {
        if (ROLE_CUSTOMER.equals(current.role())) {
            Customer customer = customerMapper.selectById(current.userId());
            if (customer == null) {
                throw new BizException(HttpStatus.UNAUTHORIZED, "账号不存在");
            }
            requireOldPassword(request.oldPassword(), customer.getPassword());
            customer.setPassword(passwordEncoder.encode(request.newPassword()));
            customer.setMustChangePassword(false);
            customerMapper.updateById(customer);
            return;
        }
        Employee employee = employeeMapper.selectById(current.userId());
        if (employee == null) {
            throw new BizException(HttpStatus.UNAUTHORIZED, "账号不存在");
        }
        requireOldPassword(request.oldPassword(), employee.getPassword());
        employee.setPassword(passwordEncoder.encode(request.newPassword()));
        employee.setMustChangePassword(false);
        employeeMapper.updateById(employee);
    }

    // 校验账号状态为启用，否则抛 403“账号已被禁用”。
    private void requireEnabled(String status) {
        if (!UserStatus.ENABLED.name().equals(status)) {
            throw new BizException(HttpStatus.FORBIDDEN, "账号已被禁用");
        }
    }

    // 校验登录密码，不匹配抛 401“用户名或密码错误”（统一文案防撞库）。
    private void requirePassword(String rawPassword, String encodedPassword) {
        if (!passwordEncoder.matches(rawPassword, encodedPassword)) {
            throw new BizException(HttpStatus.UNAUTHORIZED, "用户名或密码错误");
        }
    }

    // 校验旧密码，不匹配抛 400“原密码错误”。
    private void requireOldPassword(String rawPassword, String encodedPassword) {
        if (!passwordEncoder.matches(rawPassword, encodedPassword)) {
            throw new BizException(HttpStatus.BAD_REQUEST, "原密码错误");
        }
    }
}
